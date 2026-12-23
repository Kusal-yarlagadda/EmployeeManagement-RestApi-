package com.spring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spring.config.RateLimitFilter;
import com.spring.dto.AuthRequestDTO;
import com.spring.dto.EmployeePatchDTO;
import com.spring.dto.EmployeeRequestDTO;
import com.spring.repository.EmployeeRepository;
import com.spring.repository.IdempotencyRecordRepository;

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureObservability
class EmployeeIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private EmployeeRepository employeeRepository;

	@Autowired
	private IdempotencyRecordRepository idempotencyRecordRepository;

	@Autowired
	private CacheManager cacheManager;

	@Autowired
	private RateLimitFilter rateLimitFilter;

	private String adminToken;
	private String userToken;

	@BeforeEach
	void setUp() throws Exception {
		rateLimitFilter.reset();
		employeeRepository.deleteAll();
		idempotencyRecordRepository.deleteAll();
		cacheManager.getCacheNames().forEach(name -> {
			var cache = cacheManager.getCache(name);
			if (cache != null) {
				cache.clear();
			}
		});
		adminToken = login("admin", "admin123");
		userToken = login("user", "user123");
	}

	private String login(String username, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(new AuthRequestDTO(username, password))))
				.andExpect(status().isOk())
				.andReturn();
		JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
		return node.get("token").asText();
	}

	@Test
	void login_withInvalidPassword_returns401() throws Exception {
		mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(new AuthRequestDTO("admin", "wrong"))))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.statusCode").value(401));
	}

	@Test
	void endToEnd_crud_pagination_versioning_optimisticLocking_and_etag() throws Exception {
		// 1. Create two employees as ADMIN
		EmployeeRequestDTO emp1 = EmployeeRequestDTO.builder()
				.name("Alice Smith")
				.salary(5000.0)
				.dept("Engineering")
				.gender("Female")
				.email("alice@company.com")
				.build();

		EmployeeRequestDTO emp2 = EmployeeRequestDTO.builder()
				.name("Bob Johnson")
				.salary(9000.0)
				.dept("Engineering")
				.gender("Male")
				.email("bob@company.com")
				.build();

		MvcResult createRes1 = mockMvc.perform(post("/api/v1/employees")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(emp1)))
				.andExpect(status().isCreated())
				.andExpect(header().exists("X-Request-Id"))
				.andExpect(header().string("X-API-Version", "v1"))
				.andExpect(jsonPath("$.version").value(0))
				.andReturn();

		long aliceId = objectMapper.readTree(createRes1.getResponse().getContentAsString()).get("id").asLong();

		mockMvc.perform(post("/api/v1/employees")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(emp2)))
				.andExpect(status().isCreated());

		// 2. USER can read with Pagination & Sorting (descending by salary)
		mockMvc.perform(get("/api/v1/employees?page=0&size=1&sort=salary,desc")
				.header("Authorization", "Bearer " + userToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].name").value("Bob Johnson"))
				.andExpect(jsonPath("$.page.totalElements").value(2));

		// 3. USER is forbidden from mutating
		mockMvc.perform(delete("/api/v1/employees/" + aliceId)
				.header("Authorization", "Bearer " + userToken))
				.andExpect(status().isForbidden());

		// 4. API Versioning: v2 returns structured compensation object
		mockMvc.perform(get("/api/v2/employees/" + aliceId)
				.header("Authorization", "Bearer " + userToken))
				.andExpect(status().isOk())
				.andExpect(header().string("X-API-Version", "v2"))
				.andExpect(jsonPath("$.apiVersion").value("v2"))
				.andExpect(jsonPath("$.compensation.monthlySalary").value(5000.0))
				.andExpect(jsonPath("$.compensation.annualSalary").value(60000.0));

		// 5. HTTP Caching: ETag + 304 Not Modified
		MvcResult firstGet = mockMvc.perform(get("/api/v1/employees/" + aliceId)
				.header("Authorization", "Bearer " + userToken))
				.andExpect(status().isOk())
				.andExpect(header().exists("ETag"))
				.andExpect(header().exists("Cache-Control"))
				.andReturn();

		String etag = firstGet.getResponse().getHeader("ETag");
		assertThat(etag).isNotBlank();

		mockMvc.perform(get("/api/v1/employees/" + aliceId)
				.header("Authorization", "Bearer " + userToken)
				.header("If-None-Match", etag))
				.andExpect(status().isNotModified());

		// 6. Optimistic Locking: update with version=0 succeeds -> version becomes 1
		EmployeeRequestDTO updateReq = EmployeeRequestDTO.builder()
				.name("Alice Updated")
				.salary(6000.0)
				.dept("Engineering")
				.gender("Female")
				.email("alice@company.com")
				.version(0L)
				.build();

		mockMvc.perform(put("/api/v1/employees/" + aliceId)
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(updateReq)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.version").value(1))
				.andExpect(jsonPath("$.name").value("Alice Updated"));

		// Retrying with stale version=0 triggers 409 Conflict
		mockMvc.perform(put("/api/v1/employees/" + aliceId)
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(updateReq)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.statusCode").value(409));

		// 7. PATCH updates gender properly without touching email
		EmployeePatchDTO patchReq = EmployeePatchDTO.builder()
				.gender("Other")
				.version(1L)
				.build();

		mockMvc.perform(patch("/api/v1/employees/" + aliceId)
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(patchReq)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.gender").value("Other"))
				.andExpect(jsonPath("$.email").value("alice@company.com"))
				.andExpect(jsonPath("$.version").value(2));
	}

	@Test
	void idempotencyKey_preventsDuplicateCreatesAndDetectsPayloadMismatch() throws Exception {
		EmployeeRequestDTO req = EmployeeRequestDTO.builder()
				.name("Charlie Brown")
				.salary(7000.0)
				.dept("Finance")
				.gender("Male")
				.email("charlie@company.com")
				.build();

		// First POST with Idempotency-Key
		MvcResult first = mockMvc.perform(post("/api/v1/employees")
				.header("Authorization", "Bearer " + adminToken)
				.header("Idempotency-Key", "idem-key-123")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(req)))
				.andExpect(status().isCreated())
				.andExpect(header().string("X-Idempotent-Replayed", "false"))
				.andReturn();

		long firstId = objectMapper.readTree(first.getResponse().getContentAsString()).get("id").asLong();

		// Second identical POST with same Idempotency-Key replays cached result without creating duplicate
		MvcResult replay = mockMvc.perform(post("/api/v1/employees")
				.header("Authorization", "Bearer " + adminToken)
				.header("Idempotency-Key", "idem-key-123")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(req)))
				.andExpect(status().isCreated())
				.andExpect(header().string("X-Idempotent-Replayed", "true"))
				.andReturn();

		long replayId = objectMapper.readTree(replay.getResponse().getContentAsString()).get("id").asLong();
		assertThat(replayId).isEqualTo(firstId);
		assertThat(employeeRepository.count()).isEqualTo(1);

		// Reusing same Idempotency-Key with a DIFFERENT payload -> 409 Conflict
		req.setName("Different Name");
		mockMvc.perform(post("/api/v1/employees")
				.header("Authorization", "Bearer " + adminToken)
				.header("Idempotency-Key", "idem-key-123")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(req)))
				.andExpect(status().isConflict());
	}

	@Test
	void corsPreflight_allowsConfiguredFrontendOrigin() throws Exception {
		mockMvc.perform(options("/api/v1/employees")
				.header("Origin", "http://localhost:3000")
				.header("Access-Control-Request-Method", "GET")
				.header("Access-Control-Request-Headers", "Authorization"))
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
	}

	@Test
	void actuatorHealthAndPrometheusEndpoints_areAccessible() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));

		mockMvc.perform(get("/actuator/prometheus"))
				.andExpect(status().isOk());
	}
}
