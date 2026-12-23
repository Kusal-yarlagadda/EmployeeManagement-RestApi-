package com.spring.service;

import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.spring.apierrorresponse.DuplicateResourceException;
import com.spring.apierrorresponse.ResourceNotFoundException;
import com.spring.dto.EmployeePatchDTO;
import com.spring.dto.EmployeeRequestDTO;
import com.spring.dto.EmployeeResponseDTO;
import com.spring.dto.EmployeeV2ResponseDTO;
import com.spring.entity.Employee;
import com.spring.mapper.EmployeeMapper;
import com.spring.repository.EmployeeRepository;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class EmployeeService {

	private final EmployeeRepository employeeRepository;
	private final EmployeeMapper employeeMapper;
	private final Counter employeesCreatedCounter;

	public EmployeeService(
			EmployeeRepository employeeRepository,
			EmployeeMapper employeeMapper,
			MeterRegistry meterRegistry) {
		this.employeeRepository = employeeRepository;
		this.employeeMapper = employeeMapper;
		this.employeesCreatedCounter = Counter.builder("employees.created.count")
				.description("Total number of employees created")
				.register(meterRegistry);
	}

	@Transactional
	@Caching(evict = {
			@CacheEvict(value = "employees", allEntries = true),
			@CacheEvict(value = "employeeByEmail", allEntries = true)
	})
	public EmployeeResponseDTO saveEmployeeData(EmployeeRequestDTO request) {
		if (employeeRepository.existsByEmail(request.getEmail())) {
			throw new DuplicateResourceException("Employee with email '" + request.getEmail() + "' already exists");
		}
		Employee saved = employeeRepository.saveAndFlush(employeeMapper.toEntity(request));
		employeesCreatedCounter.increment();
		log.info("Created employee id={} email={}", saved.getId(), saved.getEmail());
		return employeeMapper.toResponseDTO(saved);
	}

	@Transactional
	@Caching(evict = {
			@CacheEvict(value = "employees", allEntries = true),
			@CacheEvict(value = "employeeById", allEntries = true),
			@CacheEvict(value = "employeeByEmail", allEntries = true)
	})
	public List<EmployeeResponseDTO> saveAllEmployeeData(List<EmployeeRequestDTO> requests) {
		for (EmployeeRequestDTO req : requests) {
			if (employeeRepository.existsByEmail(req.getEmail())) {
				throw new DuplicateResourceException("Employee with email '" + req.getEmail() + "' already exists");
			}
		}
		List<Employee> entities = requests.stream().map(employeeMapper::toEntity).toList();
		List<Employee> saved = employeeRepository.saveAllAndFlush(entities);
		employeesCreatedCounter.increment(saved.size());
		log.info("Bulk created {} employees", saved.size());
		return saved.stream().map(employeeMapper::toResponseDTO).toList();
	}

	@Transactional(readOnly = true)
	@Cacheable(value = "employees", key = "'page:' + #pageable.pageNumber + ':' + #pageable.pageSize + ':' + #pageable.sort")
	public Page<EmployeeResponseDTO> getAllEmployeeData(Pageable pageable) {
		log.debug("Fetching employees page={} size={}", pageable.getPageNumber(), pageable.getPageSize());
		return employeeRepository.findAll(pageable).map(employeeMapper::toResponseDTO);
	}

	@Transactional(readOnly = true)
	public Page<EmployeeV2ResponseDTO> getAllEmployeeDataV2(Pageable pageable) {
		log.debug("Fetching v2 employees page={} size={}", pageable.getPageNumber(), pageable.getPageSize());
		return employeeRepository.findAll(pageable).map(employeeMapper::toV2ResponseDTO);
	}

	@Transactional(readOnly = true)
	@Cacheable(value = "employeeById", key = "#id")
	public EmployeeResponseDTO getEmployeeById(Long id) {
		log.debug("Fetching employee id={} from database", id);
		Employee emp = employeeRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Employee with id " + id + " not found"));
		return employeeMapper.toResponseDTO(emp);
	}

	@Transactional(readOnly = true)
	public EmployeeV2ResponseDTO getEmployeeByIdV2(Long id) {
		Employee emp = employeeRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Employee with id " + id + " not found"));
		return employeeMapper.toV2ResponseDTO(emp);
	}

	@Transactional(readOnly = true)
	public List<EmployeeResponseDTO> getEmployeeByName(String name) {
		return employeeRepository.findByName(name).stream().map(employeeMapper::toResponseDTO).toList();
	}

	@Transactional(readOnly = true)
	@Cacheable(value = "employeeByEmail", key = "#email")
	public EmployeeResponseDTO getEmployeeByEmail(String email) {
		Employee emp = employeeRepository.findByEmail(email)
				.orElseThrow(() -> new ResourceNotFoundException("Employee with email '" + email + "' not found"));
		return employeeMapper.toResponseDTO(emp);
	}

	@Transactional(readOnly = true)
	public List<EmployeeResponseDTO> getEmployeeByDept(String dept) {
		return employeeRepository.findByDept(dept).stream().map(employeeMapper::toResponseDTO).toList();
	}

	@Transactional(readOnly = true)
	public List<EmployeeResponseDTO> getEmployeeGender(String gender) {
		return employeeRepository.findByGender(gender).stream().map(employeeMapper::toResponseDTO).toList();
	}

	@Transactional(readOnly = true)
	public List<EmployeeResponseDTO> getEmployeeByDeptAndGender(String dept, String gender) {
		return employeeRepository.findByDeptAndGender(dept, gender).stream().map(employeeMapper::toResponseDTO).toList();
	}

	@Transactional(readOnly = true)
	public List<EmployeeResponseDTO> getEmployeeByDeptOrGender(String dept, String gender) {
		return employeeRepository.findByDeptOrGender(dept, gender).stream().map(employeeMapper::toResponseDTO).toList();
	}

	@Transactional(readOnly = true)
	public List<EmployeeResponseDTO> getEmployeeSalaryBetween(double minSalary, double maxSalary) {
		if (minSalary > maxSalary) {
			throw new IllegalArgumentException("minSalary cannot be greater than maxSalary");
		}
		return employeeRepository.findBySalaryBetween(minSalary, maxSalary)
				.stream().map(employeeMapper::toResponseDTO).toList();
	}

	@Transactional(readOnly = true)
	public List<EmployeeResponseDTO> getEmployeeSalaryGreaterThan(double salary) {
		return employeeRepository.findBySalaryGreaterThan(salary).stream().map(employeeMapper::toResponseDTO).toList();
	}

	@Transactional(readOnly = true)
	public List<EmployeeResponseDTO> getEmployeeSalaryLessThan(double salary) {
		return employeeRepository.findBySalaryLessThan(salary).stream().map(employeeMapper::toResponseDTO).toList();
	}

	@Transactional(readOnly = true)
	public Page<EmployeeResponseDTO> searchEmployees(String dept, String gender, Pageable pageable) {
		Page<Employee> page;
		if (dept != null && gender != null) {
			page = employeeRepository.findByDeptAndGender(dept, gender, pageable);
		} else if (dept != null) {
			page = employeeRepository.findByDept(dept, pageable);
		} else if (gender != null) {
			page = employeeRepository.findByGender(gender, pageable);
		} else {
			page = employeeRepository.findAll(pageable);
		}
		return page.map(employeeMapper::toResponseDTO);
	}

	@Transactional
	@Caching(put = {
			@CachePut(value = "employeeById", key = "#id")
	}, evict = {
			@CacheEvict(value = "employees", allEntries = true),
			@CacheEvict(value = "employeeByEmail", allEntries = true)
	})
	public EmployeeResponseDTO updateEmployeeById(Long id, EmployeeRequestDTO request) {
		Employee existing = employeeRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Employee with id " + id + " not found"));

		verifyVersion(existing, request.getVersion());

		if (!existing.getEmail().equalsIgnoreCase(request.getEmail())
				&& employeeRepository.existsByEmail(request.getEmail())) {
			throw new DuplicateResourceException("Employee with email '" + request.getEmail() + "' already exists");
		}

		existing.setName(request.getName());
		existing.setSalary(request.getSalary());
		existing.setDept(request.getDept());
		existing.setGender(request.getGender());
		existing.setEmail(request.getEmail());

		Employee updated = employeeRepository.saveAndFlush(existing);
		log.info("Updated employee id={} version={}", updated.getId(), updated.getVersion());
		return employeeMapper.toResponseDTO(updated);
	}

	@Transactional
	@Caching(put = {
			@CachePut(value = "employeeById", key = "#id")
	}, evict = {
			@CacheEvict(value = "employees", allEntries = true),
			@CacheEvict(value = "employeeByEmail", allEntries = true)
	})
	public EmployeeResponseDTO partialUpdateEmployee(Long id, EmployeePatchDTO patch) {
		Employee existing = employeeRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Employee with id " + id + " not found"));

		verifyVersion(existing, patch.getVersion());

		if (patch.getName() != null) {
			existing.setName(patch.getName());
		}
		if (patch.getSalary() != null) {
			existing.setSalary(patch.getSalary());
		}
		if (patch.getDept() != null) {
			existing.setDept(patch.getDept());
		}
		if (patch.getGender() != null) {
			existing.setGender(patch.getGender());
		}
		if (patch.getEmail() != null) {
			if (!existing.getEmail().equalsIgnoreCase(patch.getEmail())
					&& employeeRepository.existsByEmail(patch.getEmail())) {
				throw new DuplicateResourceException("Employee with email '" + patch.getEmail() + "' already exists");
			}
			existing.setEmail(patch.getEmail());
		}

		Employee updated = employeeRepository.saveAndFlush(existing);
		log.info("Partially updated employee id={} version={}", updated.getId(), updated.getVersion());
		return employeeMapper.toResponseDTO(updated);
	}

	@Transactional
	@Caching(evict = {
			@CacheEvict(value = "employees", allEntries = true),
			@CacheEvict(value = "employeeById", key = "#id"),
			@CacheEvict(value = "employeeByEmail", allEntries = true)
	})
	public void deleteById(Long id) {
		if (!employeeRepository.existsById(id)) {
			throw new ResourceNotFoundException("Employee with id " + id + " not found");
		}
		employeeRepository.deleteById(id);
		log.info("Deleted employee id={}", id);
	}

	@Transactional
	@Caching(evict = {
			@CacheEvict(value = "employees", allEntries = true),
			@CacheEvict(value = "employeeById", allEntries = true),
			@CacheEvict(value = "employeeByEmail", key = "#email")
	})
	public void deleteByEmail(String email) {
		if (!employeeRepository.existsByEmail(email)) {
			throw new ResourceNotFoundException("Employee with email '" + email + "' not found");
		}
		employeeRepository.deleteByEmail(email);
		log.info("Deleted employee email={}", email);
	}

	@Transactional
	@Caching(evict = {
			@CacheEvict(value = "employees", allEntries = true),
			@CacheEvict(value = "employeeById", allEntries = true),
			@CacheEvict(value = "employeeByEmail", allEntries = true)
	})
	public void deleteEmployeeByDept(String dept) {
		employeeRepository.deleteByDept(dept);
		log.info("Deleted employees in dept={}", dept);
	}

	@Transactional
	@Caching(evict = {
			@CacheEvict(value = "employees", allEntries = true),
			@CacheEvict(value = "employeeById", allEntries = true),
			@CacheEvict(value = "employeeByEmail", allEntries = true)
	})
	public void deleteByDeptAndGender(String dept, String gender) {
		employeeRepository.deleteByDeptAndGender(dept, gender);
		log.info("Deleted employees in dept={} gender={}", dept, gender);
	}

	@Transactional
	@Caching(evict = {
			@CacheEvict(value = "employees", allEntries = true),
			@CacheEvict(value = "employeeById", allEntries = true),
			@CacheEvict(value = "employeeByEmail", allEntries = true)
	})
	public void deleteByEmployeeSalaryLessThan(double salary) {
		employeeRepository.deleteBySalaryLessThan(salary);
		log.info("Deleted employees with salary < {}", salary);
	}

	@Transactional
	@Caching(evict = {
			@CacheEvict(value = "employees", allEntries = true),
			@CacheEvict(value = "employeeById", allEntries = true),
			@CacheEvict(value = "employeeByEmail", allEntries = true)
	})
	public void deleteByEmployeeSalaryGreaterThan(double salary) {
		employeeRepository.deleteBySalaryGreaterThan(salary);
		log.info("Deleted employees with salary > {}", salary);
	}

	private void verifyVersion(Employee existing, Long expectedVersion) {
		if (expectedVersion != null && !expectedVersion.equals(existing.getVersion())) {
			throw new ObjectOptimisticLockingFailureException(Employee.class, existing.getId());
		}
	}
}
