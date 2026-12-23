package com.spring.mapper;

import org.springframework.stereotype.Component;

import com.spring.dto.EmployeeRequestDTO;
import com.spring.dto.EmployeeResponseDTO;
import com.spring.dto.EmployeeV2ResponseDTO;
import com.spring.entity.Employee;

@Component
public class EmployeeMapper {

	public Employee toEntity(EmployeeRequestDTO dto) {
		return Employee.builder()
				.name(dto.getName())
				.salary(dto.getSalary())
				.dept(dto.getDept())
				.gender(dto.getGender())
				.email(dto.getEmail())
				.build();
	}

	public EmployeeResponseDTO toResponseDTO(Employee entity) {
		return EmployeeResponseDTO.builder()
				.id(entity.getId())
				.name(entity.getName())
				.salary(entity.getSalary())
				.dept(entity.getDept())
				.gender(entity.getGender())
				.email(entity.getEmail())
				.version(entity.getVersion())
				.createdAt(entity.getCreatedAt())
				.updatedAt(entity.getUpdatedAt())
				.build();
	}

	public EmployeeV2ResponseDTO toV2ResponseDTO(Employee entity) {
		return EmployeeV2ResponseDTO.builder()
				.id(entity.getId())
				.name(entity.getName())
				.dept(entity.getDept())
				.gender(entity.getGender())
				.email(entity.getEmail())
				.compensation(EmployeeV2ResponseDTO.CompensationDTO.builder()
						.monthlySalary(entity.getSalary())
						.annualSalary(entity.getSalary() * 12.0)
						.currency("USD")
						.build())
				.version(entity.getVersion())
				.createdAt(entity.getCreatedAt())
				.updatedAt(entity.getUpdatedAt())
				.apiVersion("v2")
				.build();
	}
}
