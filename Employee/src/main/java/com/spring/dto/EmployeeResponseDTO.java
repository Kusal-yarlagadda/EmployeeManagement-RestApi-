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
public class EmployeeResponseDTO {

	private Long id;
	private String name;
	private double salary;
	private String dept;
	private String gender;
	private String email;
	private Long version;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
}
