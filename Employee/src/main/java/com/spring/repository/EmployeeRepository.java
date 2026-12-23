package com.spring.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.spring.entity.Employee;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

	boolean existsByEmail(String email);

	List<Employee> findByName(String name);

	Optional<Employee> findByEmail(String email);

	List<Employee> findByDept(String dept);

	Page<Employee> findByDept(String dept, Pageable pageable);

	List<Employee> findByGender(String gender);

	Page<Employee> findByGender(String gender, Pageable pageable);

	List<Employee> findByDeptAndGender(String dept, String gender);

	Page<Employee> findByDeptAndGender(String dept, String gender, Pageable pageable);

	List<Employee> findByDeptOrGender(String dept, String gender);

	List<Employee> findBySalaryBetween(double minSalary, double maxSalary);

	List<Employee> findBySalaryGreaterThan(double salary);

	List<Employee> findBySalaryLessThan(double salary);

	void deleteByEmail(String email);

	void deleteByDept(String dept);

	void deleteByDeptAndGender(String dept, String gender);

	void deleteBySalaryLessThan(double salary);

	void deleteBySalaryGreaterThan(double salary);
}
