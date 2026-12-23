package com.spring.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeV2ResponseDTO {

	private Long id;
	private String name;
	private String dept;
	private String gender;
	private String email;
	private CompensationDTO compensation;
	private Long version;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	private String apiVersion;

	@Data
	@Builder
	@NoArgsConstructor
	@AllArgsConstructor
	public static class CompensationDTO {
		private double monthlySalary;
		private double annualSalary;
		private String currency;
	}
}
