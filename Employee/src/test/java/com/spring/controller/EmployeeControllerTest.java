package com.spring.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spring.apierrorresponse.ResourceNotFoundException;
import com.spring.dto.EmployeeRequestDTO;
import com.spring.dto.EmployeeResponseDTO;
import com.spring.globalexceptionhandler.GlobalExceptionHandler;
import com.spring.security.JwtAuthenticationFilter;
import com.spring.security.JwtService;
import com.spring.security.SecurityConfig;
import com.spring.service.EmployeeService;
import com.spring.service.IdempotencyService;
import com.spring.service.IdempotencyService.IdempotentResult;

@WebMvcTest(controllers = EmployeeController.class)
@Import({ SecurityConfig.class, JwtService.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class })
class EmployeeControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@MockitoBean
	private EmployeeService employeeService;

	@MockitoBean
	private IdempotencyService idempotencyService;

	@Test
	void getAllEmployees_withoutAuth_returns401() throws Exception {
		mockMvc.perform(get("/api/v1/employees"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.statusCode").value(401));
	}

	@Test
	@WithMockUser(roles = "USER")
	void getAllEmployees_asUser_returns200WithPage() throws Exception {
		EmployeeResponseDTO dto = EmployeeResponseDTO.builder()
				.id(1L)
				.name("Alice Smith")
				.salary(80000.0)
				.dept("Engineering")
				.gender("Female")
				.email("alice@example.com")
				.version(0L)
				.build();

		when(employeeService.getAllEmployeeData(any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(dto), PageRequest.of(0, 10), 1));

		mockMvc.perform(get("/api/v1/employees?page=0&size=10"))
				.andExpect(status().isOk())
				.andExpect(header().string("X-API-Version", "v1"))
				.andExpect(jsonPath("$.content[0].name").value("Alice Smith"))
				.andExpect(jsonPath("$.page.totalElements").value(1));
	}

	@Test
	@WithMockUser(roles = "USER")
	void createEmployee_asUser_returns403Forbidden() throws Exception {
		EmployeeRequestDTO request = EmployeeRequestDTO.builder()
				.name("Alice Smith")
				.salary(80000.0)
				.dept("Engineering")
				.gender("Female")
				.email("alice@example.com")
				.build();

		mockMvc.perform(post("/api/v1/employees")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.statusCode").value(403));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void createEmployee_withInvalidPayload_returns400WithValidationErrors() throws Exception {
		EmployeeRequestDTO invalid = EmployeeRequestDTO.builder()
				.name("Al")
				.salary(500.0)
				.dept("")
				.gender("Unknown")
				.email("not-an-email")
				.build();

		mockMvc.perform(post("/api/v1/employees")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(invalid)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.validationErrors.name").exists())
				.andExpect(jsonPath("$.validationErrors.salary").exists())
				.andExpect(jsonPath("$.validationErrors.email").exists())
				.andExpect(jsonPath("$.validationErrors.gender").exists());
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	@SuppressWarnings("unchecked")
	void createEmployee_asAdmin_returns201WithHateoasLinks() throws Exception {
		EmployeeRequestDTO request = EmployeeRequestDTO.builder()
				.name("Alice Smith")
				.salary(80000.0)
				.dept("Engineering")
				.gender("Female")
				.email("alice@example.com")
				.build();

		EmployeeResponseDTO created = EmployeeResponseDTO.builder()
				.id(1L)
				.name("Alice Smith")
				.salary(80000.0)
				.dept("Engineering")
				.gender("Female")
				.email("alice@example.com")
				.version(0L)
				.build();

		when(idempotencyService.execute(any(), any(), eq(EmployeeResponseDTO.class), any(Supplier.class)))
				.thenReturn(new IdempotentResult<>(created, false));

		mockMvc.perform(post("/api/v1/employees")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(1))
				.andExpect(jsonPath("$._links.self.href").exists())
				.andExpect(jsonPath("$._links.all-employees.href").exists());
	}

	@Test
	@WithMockUser(roles = "USER")
	void getEmployeeById_whenNotFound_returns404() throws Exception {
		when(employeeService.getEmployeeById(999L))
				.thenThrow(new ResourceNotFoundException("Employee with id 999 not found"));

		mockMvc.perform(get("/api/v1/employees/999"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.statusCode").value(404))
				.andExpect(jsonPath("$.errorMessage").value("Employee with id 999 not found"));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void deleteEmployee_asAdmin_returns204() throws Exception {
		mockMvc.perform(delete("/api/v1/employees/1"))
				.andExpect(status().isNoContent());
	}
}
