package com.spring.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeRequestDTO {

	@NotBlank(message = "Name is required")
	@Size(min = 3, max = 30, message = "Name must be between 3 and 30 characters")
	private String name;

	@NotNull(message = "Salary is required")
	@Min(value = 1000, message = "Salary must be at least 1000")
	private Double salary;

	@NotBlank(message = "Department is required")
	private String dept;

	@NotBlank(message = "Gender is required")
	@Pattern(regexp = "Male|Female|Other", message = "Gender must be Male, Female, or Other")
	private String gender;

	@NotBlank(message = "Email is required")
	@Email(message = "Email must be valid")
	private String email;

	/**
	 * Optional optimistic locking version; when provided on PUT, must match the current entity version.
	 */
	private Long version;
}
