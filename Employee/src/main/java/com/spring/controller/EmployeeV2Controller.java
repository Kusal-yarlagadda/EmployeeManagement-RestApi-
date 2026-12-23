package com.spring.controller;

import java.util.concurrent.TimeUnit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.spring.dto.EmployeeV2ResponseDTO;
import com.spring.service.EmployeeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v2/employees")
@RequiredArgsConstructor
@Tag(name = "Employees v2", description = "Version 2 Employee API with structured compensation payload")
public class EmployeeV2Controller {

	private static final String API_VERSION = "v2";
	private static final CacheControl READ_CACHE_CONTROL = CacheControl.maxAge(30, TimeUnit.SECONDS).cachePrivate();

	private final EmployeeService employeeService;

	@GetMapping
	@Operation(summary = "Get paginated employees (v2 enriched format)")
	public ResponseEntity<Page<EmployeeV2ResponseDTO>> getAllEmployeesV2(
			@PageableDefault(size = 10, sort = "id") Pageable pageable) {
		Page<EmployeeV2ResponseDTO> page = employeeService.getAllEmployeeDataV2(pageable);
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(page);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Get employee by ID (v2 enriched format)")
	public ResponseEntity<EmployeeV2ResponseDTO> getEmployeeByIdV2(@PathVariable("id") Long id) {
		EmployeeV2ResponseDTO dto = employeeService.getEmployeeByIdV2(id);
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(dto);
	}
}
