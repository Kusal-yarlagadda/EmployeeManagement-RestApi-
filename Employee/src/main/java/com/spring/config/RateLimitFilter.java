package com.spring.config;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.spring.apierrorresponse.APIErrorResponse;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RateLimitFilter extends OncePerRequestFilter {

	private final ObjectMapper objectMapper;
	private final boolean enabled;
	private final int capacity;
	private final int refillPerMinute;
	private final Cache<String, TokenBucket> buckets;

	public RateLimitFilter(
			ObjectMapper objectMapper,
			@Value("${app.rate-limit.enabled:true}") boolean enabled,
			@Value("${app.rate-limit.capacity:60}") int capacity,
			@Value("${app.rate-limit.refill-per-minute:60}") int refillPerMinute) {
		this.objectMapper = objectMapper;
		this.enabled = enabled;
		this.capacity = capacity;
		this.refillPerMinute = refillPerMinute;
		this.buckets = Caffeine.newBuilder()
				.expireAfterAccess(Duration.ofMinutes(10))
				.maximumSize(10_000)
				.build();
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getRequestURI();
		return !enabled
				|| path.startsWith("/actuator")
				|| path.startsWith("/swagger-ui")
				|| path.startsWith("/v3/api-docs")
				|| path.startsWith("/h2-console");
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {

		String clientKey = resolveClientIp(request);
		TokenBucket bucket = buckets.get(clientKey, k -> new TokenBucket(capacity, refillPerMinute));

		long remaining = bucket.tryConsume();
		response.setHeader("X-Rate-Limit-Limit", String.valueOf(capacity));
		response.setHeader("X-Rate-Limit-Remaining", String.valueOf(Math.max(remaining, 0)));

		if (remaining < 0) {
			log.warn("Rate limit exceeded for client={} on {}", clientKey, request.getRequestURI());
			response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
			response.setHeader("Retry-After", "60");
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			APIErrorResponse error = APIErrorResponse.builder()
					.timeStamp(LocalDateTime.now())
					.statusCode(HttpStatus.TOO_MANY_REQUESTS.value())
					.errorMessage("Rate limit exceeded. Too many requests; please try again later.")
					.path(request.getRequestURI())
					.build();
			objectMapper.writeValue(response.getOutputStream(), error);
			return;
		}

		filterChain.doFilter(request, response);
	}

	public void reset() {
		buckets.invalidateAll();
	}

	private String resolveClientIp(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-For");
		if (forwarded != null && !forwarded.isBlank()) {
			return forwarded.split(",")[0].trim();
		}
		return request.getRemoteAddr();
	}

	private static final class TokenBucket {
		private final int capacity;
		private final double tokensPerNano;
		private double availableTokens;
		private long lastRefillNanos;

		TokenBucket(int capacity, int refillPerMinute) {
			this.capacity = capacity;
			this.tokensPerNano = refillPerMinute / 60_000_000_000.0;
			this.availableTokens = capacity;
			this.lastRefillNanos = System.nanoTime();
		}

		synchronized long tryConsume() {
			long now = System.nanoTime();
			long elapsed = now - lastRefillNanos;
			if (elapsed > 0) {
				availableTokens = Math.min(capacity, availableTokens + elapsed * tokensPerNano);
				lastRefillNanos = now;
			}
			if (availableTokens >= 1.0) {
				availableTokens -= 1.0;
				return (long) Math.floor(availableTokens);
			}
			return -1;
		}
	}
}
