package com.spring;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.spring.config.RateLimitFilter;

@SpringBootTest(properties = {
		"app.rate-limit.enabled=true",
		"app.rate-limit.capacity=3",
		"app.rate-limit.refill-per-minute=1"
})
@AutoConfigureMockMvc
class RateLimitIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private RateLimitFilter rateLimitFilter;

	@BeforeEach
	void setUp() {
		rateLimitFilter.reset();
	}

	@Test
	@WithMockUser(roles = "USER")
	void requestsBeyondCapacity_return429TooManyRequests() throws Exception {
		for (int i = 0; i < 3; i++) {
			mockMvc.perform(get("/api/v1/employees")
					.header("X-Forwarded-For", "198.51.100.42"))
					.andExpect(status().isOk())
					.andExpect(header().string("X-Rate-Limit-Limit", "3"));
		}

		mockMvc.perform(get("/api/v1/employees")
				.header("X-Forwarded-For", "198.51.100.42"))
				.andExpect(status().isTooManyRequests())
				.andExpect(header().exists("Retry-After"))
				.andExpect(jsonPath("$.statusCode").value(429));
	}
}
