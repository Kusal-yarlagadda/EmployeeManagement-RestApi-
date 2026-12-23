package com.spring.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.spring.apierrorresponse.DuplicateResourceException;
import com.spring.apierrorresponse.ResourceNotFoundException;
import com.spring.dto.EmployeePatchDTO;
import com.spring.dto.EmployeeRequestDTO;
import com.spring.dto.EmployeeResponseDTO;
import com.spring.entity.Employee;
import com.spring.mapper.EmployeeMapper;
import com.spring.repository.EmployeeRepository;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

	@Mock
	private EmployeeRepository employeeRepository;

	private EmployeeService employeeService;
	private EmployeeMapper employeeMapper;

	@BeforeEach
	void setUp() {
		employeeMapper = new EmployeeMapper();
		employeeService = new EmployeeService(employeeRepository, employeeMapper, new SimpleMeterRegistry());
	}

	@Test
	void saveEmployeeData_createsEmployeeWhenEmailIsUnique() {
		EmployeeRequestDTO request = EmployeeRequestDTO.builder()
				.name("Alice Smith")
				.salary(75000.0)
				.dept("Engineering")
				.gender("Female")
				.email("alice@example.com")
				.build();

		Employee saved = Employee.builder()
				.id(1L)
				.name("Alice Smith")
				.salary(75000.0)
				.dept("Engineering")
				.gender("Female")
				.email("alice@example.com")
				.version(0L)
				.build();

		when(employeeRepository.existsByEmail("alice@example.com")).thenReturn(false);
		when(employeeRepository.saveAndFlush(any(Employee.class))).thenReturn(saved);

		EmployeeResponseDTO result = employeeService.saveEmployeeData(request);

		assertThat(result.getId()).isEqualTo(1L);
		assertThat(result.getEmail()).isEqualTo("alice@example.com");
		assertThat(result.getVersion()).isEqualTo(0L);
	}

	@Test
	void saveEmployeeData_throwsConflictWhenEmailAlreadyExists() {
		EmployeeRequestDTO request = EmployeeRequestDTO.builder()
				.name("Alice Smith")
				.salary(75000.0)
				.dept("Engineering")
				.gender("Female")
				.email("alice@example.com")
				.build();

		when(employeeRepository.existsByEmail("alice@example.com")).thenReturn(true);

		assertThatThrownBy(() -> employeeService.saveEmployeeData(request))
				.isInstanceOf(DuplicateResourceException.class)
				.hasMessageContaining("alice@example.com");
	}

	@Test
	void getAllEmployeeData_returnsPaginatedDtos() {
		Employee emp = Employee.builder()
				.id(1L)
				.name("Bob Jones")
				.salary(50000.0)
				.dept("HR")
				.gender("Male")
				.email("bob@example.com")
				.version(0L)
				.build();

		PageRequest pageable = PageRequest.of(0, 5);
		when(employeeRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(emp), pageable, 1));

		Page<EmployeeResponseDTO> page = employeeService.getAllEmployeeData(pageable);

		assertThat(page.getTotalElements()).isEqualTo(1);
		assertThat(page.getContent().get(0).getName()).isEqualTo("Bob Jones");
	}

	@Test
	void getEmployeeById_throwsWhenNotFound() {
		when(employeeRepository.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> employeeService.getEmployeeById(99L))
				.isInstanceOf(ResourceNotFoundException.class);
	}

	@Test
	void partialUpdateEmployee_updatesGenderWithoutOverwritingEmail() {
		Employee existing = Employee.builder()
				.id(1L)
				.name("Alex Doe")
				.salary(60000.0)
				.dept("IT")
				.gender("Male")
				.email("alex@example.com")
				.version(1L)
				.build();

		when(employeeRepository.findById(1L)).thenReturn(Optional.of(existing));
		when(employeeRepository.saveAndFlush(any(Employee.class))).thenAnswer(inv -> inv.getArgument(0));

		EmployeePatchDTO patch = EmployeePatchDTO.builder()
				.gender("Other")
				.salary(65000.0)
				.version(1L)
				.build();

		EmployeeResponseDTO updated = employeeService.partialUpdateEmployee(1L, patch);

		assertThat(updated.getGender()).isEqualTo("Other");
		assertThat(updated.getEmail()).isEqualTo("alex@example.com");
		assertThat(updated.getSalary()).isEqualTo(65000.0);
	}

	@Test
	void updateEmployeeById_throwsOptimisticLockingFailureWhenVersionMismatches() {
		Employee existing = Employee.builder()
				.id(1L)
				.name("Alex Doe")
				.salary(60000.0)
				.dept("IT")
				.gender("Male")
				.email("alex@example.com")
				.version(2L)
				.build();

		when(employeeRepository.findById(1L)).thenReturn(Optional.of(existing));

		EmployeeRequestDTO staleRequest = EmployeeRequestDTO.builder()
				.name("Alex Updated")
				.salary(70000.0)
				.dept("IT")
				.gender("Male")
				.email("alex@example.com")
				.version(1L)
				.build();

		assertThatThrownBy(() -> employeeService.updateEmployeeById(1L, staleRequest))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
	}

	@Test
	void deleteById_deletesWhenPresent() {
		when(employeeRepository.existsById(1L)).thenReturn(true);

		employeeService.deleteById(1L);

		verify(employeeRepository).deleteById(1L);
	}

	@Test
	void getEmployeeSalaryBetween_throwsWhenMinGreaterThanMax() {
		assertThatThrownBy(() -> employeeService.getEmployeeSalaryBetween(90000, 50000))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
