package com.spring.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.hateoas.EntityModel;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.spring.dto.EmployeePatchDTO;
import com.spring.dto.EmployeeRequestDTO;
import com.spring.dto.EmployeeResponseDTO;
import com.spring.service.EmployeeService;
import com.spring.service.IdempotencyService;
import com.spring.service.IdempotencyService.IdempotentResult;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;

@Validated
@RestController
@RequestMapping("/api/v1/employees")
@RequiredArgsConstructor
@Tag(name = "Employees v1", description = "Employee CRUD, filtering, and pagination API (v1)")
public class EmployeeController {

	private static final String API_VERSION = "v1";
	private static final CacheControl READ_CACHE_CONTROL = CacheControl.maxAge(30, TimeUnit.SECONDS).cachePrivate();

	private final EmployeeService employeeService;
	private final IdempotencyService idempotencyService;

	@PostMapping
	@Operation(summary = "Create an employee (supports Idempotency-Key header)")
	public ResponseEntity<EntityModel<EmployeeResponseDTO>> createEmployee(
			@Valid @RequestBody EmployeeRequestDTO request,
			@RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {

		IdempotentResult<EmployeeResponseDTO> result = idempotencyService.execute(
				idempotencyKey,
				request,
				EmployeeResponseDTO.class,
				() -> employeeService.saveEmployeeData(request));

		EmployeeResponseDTO created = result.body();
		EntityModel<EmployeeResponseDTO> model = toHateoasModel(created);

		return ResponseEntity.status(HttpStatus.CREATED)
				.header("X-API-Version", API_VERSION)
				.header("X-Idempotent-Replayed", String.valueOf(result.replayed()))
				.body(model);
	}

	@PostMapping("/bulk")
	@Operation(summary = "Bulk create employees")
	public ResponseEntity<List<EmployeeResponseDTO>> saveAllEmployeeData(
			@RequestBody @NotEmpty(message = "Employee list must not be empty") List<@Valid EmployeeRequestDTO> employees) {
		List<EmployeeResponseDTO> saved = employeeService.saveAllEmployeeData(employees);
		return ResponseEntity.status(HttpStatus.CREATED)
				.header("X-API-Version", API_VERSION)
				.body(saved);
	}

	@GetMapping
	@Operation(summary = "Get paginated and sorted list of employees")
	public ResponseEntity<Page<EmployeeResponseDTO>> getAllEmployees(
			@PageableDefault(size = 10, sort = "id") Pageable pageable) {
		Page<EmployeeResponseDTO> page = employeeService.getAllEmployeeData(pageable);
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(page);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Get employee by ID (with HATEOAS links and ETag caching)")
	public ResponseEntity<EntityModel<EmployeeResponseDTO>> getEmployeeById(@PathVariable("id") Long id) {
		EmployeeResponseDTO employee = employeeService.getEmployeeById(id);
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(toHateoasModel(employee));
	}

	@GetMapping("/name/{name}")
	@Operation(summary = "Find employees by exact name")
	public ResponseEntity<List<EmployeeResponseDTO>> getEmployeeByName(@PathVariable("name") String name) {
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(employeeService.getEmployeeByName(name));
	}

	@GetMapping("/email/{email}")
	@Operation(summary = "Find employee by email")
	public ResponseEntity<EmployeeResponseDTO> getEmployeeByEmail(@PathVariable("email") String email) {
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(employeeService.getEmployeeByEmail(email));
	}

	@GetMapping("/search")
	@Operation(summary = "Search employees by optional department and/or gender with pagination")
	public ResponseEntity<Page<EmployeeResponseDTO>> searchEmployees(
			@RequestParam(required = false) String dept,
			@RequestParam(required = false) String gender,
			@PageableDefault(size = 10, sort = "id") Pageable pageable) {
		Page<EmployeeResponseDTO> page = employeeService.searchEmployees(dept, gender, pageable);
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(page);
	}

	@GetMapping("/filter-by-dept")
	@Operation(summary = "Filter employees by department")
	public ResponseEntity<List<EmployeeResponseDTO>> getEmployeeByDept(@RequestParam("dept") String dept) {
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(employeeService.getEmployeeByDept(dept));
	}

	@GetMapping("/filter-by-gender")
	@Operation(summary = "Filter employees by gender")
	public ResponseEntity<List<EmployeeResponseDTO>> getEmployeeByGender(@RequestParam("gender") String gender) {
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(employeeService.getEmployeeGender(gender));
	}

	@GetMapping("/filter-and")
	@Operation(summary = "Filter employees by department AND gender")
	public ResponseEntity<List<EmployeeResponseDTO>> getEmpByDeptAndGender(
			@RequestParam("dept") String dept,
			@RequestParam("gender") String gender) {
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(employeeService.getEmployeeByDeptAndGender(dept, gender));
	}

	@GetMapping("/filter-or")
	@Operation(summary = "Filter employees by department OR gender")
	public ResponseEntity<List<EmployeeResponseDTO>> getEmpByDeptOrGender(
			@RequestParam("dept") String dept,
			@RequestParam("gender") String gender) {
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(employeeService.getEmployeeByDeptOrGender(dept, gender));
	}

	@GetMapping("/salary-range")
	@Operation(summary = "Filter employees within a salary range")
	public ResponseEntity<List<EmployeeResponseDTO>> getEmployeeSalaryRange(
			@RequestParam("minSalary") double minSalary,
			@RequestParam("maxSalary") double maxSalary) {
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(employeeService.getEmployeeSalaryBetween(minSalary, maxSalary));
	}

	@GetMapping("/salary-max")
	@Operation(summary = "Filter employees with salary greater than threshold")
	public ResponseEntity<List<EmployeeResponseDTO>> getEmployeesWithSalaryGreaterThan(
			@RequestParam("salary") double salary) {
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(employeeService.getEmployeeSalaryGreaterThan(salary));
	}

	@GetMapping("/salary-min")
	@Operation(summary = "Filter employees with salary less than threshold")
	public ResponseEntity<List<EmployeeResponseDTO>> getEmployeesWithSalaryLessThan(
			@RequestParam("salary") double salary) {
		return ResponseEntity.ok()
				.cacheControl(READ_CACHE_CONTROL)
				.header("X-API-Version", API_VERSION)
				.body(employeeService.getEmployeeSalaryLessThan(salary));
	}

	@PutMapping("/{id}")
	@Operation(summary = "Fully update an employee by ID (supports optimistic locking via version)")
	public ResponseEntity<EmployeeResponseDTO> updateEmployeeById(
			@PathVariable("id") Long id,
			@Valid @RequestBody EmployeeRequestDTO request) {
		EmployeeResponseDTO updated = employeeService.updateEmployeeById(id, request);
		return ResponseEntity.ok()
				.header("X-API-Version", API_VERSION)
				.body(updated);
	}

	@PatchMapping("/{id}")
	@Operation(summary = "Partially update an employee by ID (supports optimistic locking via version)")
	public ResponseEntity<EmployeeResponseDTO> partialUpdateEmployeeById(
			@PathVariable("id") Long id,
			@Valid @RequestBody EmployeePatchDTO patch) {
		EmployeeResponseDTO updated = employeeService.partialUpdateEmployee(id, patch);
		return ResponseEntity.ok()
				.header("X-API-Version", API_VERSION)
				.body(updated);
	}

	@DeleteMapping("/{id}")
	@Operation(summary = "Delete employee by ID")
	public ResponseEntity<Void> deleteEmpById(@PathVariable("id") Long id) {
		employeeService.deleteById(id);
		return ResponseEntity.noContent()
				.header("X-API-Version", API_VERSION)
				.build();
	}

	@DeleteMapping("/email/{email}")
	@Operation(summary = "Delete employee by email")
	public ResponseEntity<Void> deleteEmpByEmail(@PathVariable("email") String email) {
		employeeService.deleteByEmail(email);
		return ResponseEntity.noContent()
				.header("X-API-Version", API_VERSION)
				.build();
	}

	@DeleteMapping("/by-dept")
	@Operation(summary = "Delete employees by department")
	public ResponseEntity<Void> deleteEmpByDept(@RequestParam("dept") String dept) {
		employeeService.deleteEmployeeByDept(dept);
		return ResponseEntity.noContent()
				.header("X-API-Version", API_VERSION)
				.build();
	}

	@DeleteMapping("/by-dept-and-gender")
	@Operation(summary = "Delete employees by department and gender")
	public ResponseEntity<Void> deleteEmpByDeptAndGender(
			@RequestParam("dept") String dept,
			@RequestParam("gender") String gender) {
		employeeService.deleteByDeptAndGender(dept, gender);
		return ResponseEntity.noContent()
				.header("X-API-Version", API_VERSION)
				.build();
	}

	@DeleteMapping("/salary-greater-than")
	@Operation(summary = "Delete employees with salary greater than threshold")
	public ResponseEntity<Void> deleteEmployeeSalGreaterThan(@RequestParam("salary") double salary) {
		employeeService.deleteByEmployeeSalaryGreaterThan(salary);
		return ResponseEntity.noContent()
				.header("X-API-Version", API_VERSION)
				.build();
	}

	@DeleteMapping("/salary-less-than")
	@Operation(summary = "Delete employees with salary less than threshold")
	public ResponseEntity<Void> deleteEmployeeSalLessThan(@RequestParam("salary") double salary) {
		employeeService.deleteByEmployeeSalaryLessThan(salary);
		return ResponseEntity.noContent()
				.header("X-API-Version", API_VERSION)
				.build();
	}

	private EntityModel<EmployeeResponseDTO> toHateoasModel(EmployeeResponseDTO dto) {
		EntityModel<EmployeeResponseDTO> model = EntityModel.of(dto);
		model.add(linkTo(methodOn(EmployeeController.class).getEmployeeById(dto.getId())).withSelfRel());
		model.add(linkTo(methodOn(EmployeeController.class).getAllEmployees(Pageable.unpaged())).withRel("all-employees"));
		return model;
	}
}
