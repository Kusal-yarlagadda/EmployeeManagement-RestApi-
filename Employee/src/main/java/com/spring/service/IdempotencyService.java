package com.spring.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spring.apierrorresponse.DuplicateResourceException;
import com.spring.entity.IdempotencyRecord;
import com.spring.repository.IdempotencyRecordRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdempotencyService {

	private final IdempotencyRecordRepository idempotencyRecordRepository;
	private final ObjectMapper objectMapper;

	public record IdempotentResult<T>(T body, boolean replayed) {
	}

	@Transactional
	public <T> IdempotentResult<T> execute(
			String idempotencyKey,
			Object requestPayload,
			Class<T> responseType,
			Supplier<T> action) {

		if (idempotencyKey == null || idempotencyKey.isBlank()) {
			return new IdempotentResult<>(action.get(), false);
		}

		String requestHash = hashPayload(requestPayload);
		Optional<IdempotencyRecord> existing = idempotencyRecordRepository.findById(idempotencyKey);

		if (existing.isPresent()) {
			IdempotencyRecord record = existing.get();
			if (!record.getRequestHash().equals(requestHash)) {
				throw new DuplicateResourceException(
						"Idempotency-Key '" + idempotencyKey + "' was already used with a different request payload");
			}
			log.info("Replaying idempotent response for key={}", idempotencyKey);
			return new IdempotentResult<>(deserialize(record.getResponseBody(), responseType), true);
		}

		T result = action.get();
		IdempotencyRecord record = IdempotencyRecord.builder()
				.idempotencyKey(idempotencyKey)
				.requestHash(requestHash)
				.statusCode(HttpStatus.CREATED.value())
				.responseBody(serialize(result))
				.build();
		idempotencyRecordRepository.save(record);
		log.info("Stored idempotency record for key={}", idempotencyKey);
		return new IdempotentResult<>(result, false);
	}

	private String hashPayload(Object payload) {
		try {
			String json = objectMapper.writeValueAsString(payload);
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] hash = digest.digest(json.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hash);
		} catch (JsonProcessingException | NoSuchAlgorithmException e) {
			throw new IllegalStateException("Failed to hash idempotent request payload", e);
		}
	}

	private String serialize(Object value) {
		try {
			return objectMapper.writeValueAsString(value);
		} catch (JsonProcessingException e) {
			throw new IllegalStateException("Failed to serialize idempotent response", e);
		}
	}

	private <T> T deserialize(String json, Class<T> type) {
		try {
			return objectMapper.readValue(json, type);
		} catch (JsonProcessingException e) {
			throw new IllegalStateException("Failed to deserialize cached idempotent response", e);
		}
	}
}
