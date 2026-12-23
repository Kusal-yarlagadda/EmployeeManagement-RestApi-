package com.spring.apierrorresponse;

import java.time.LocalDateTime;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class APIErrorResponse {

	private LocalDateTime timeStamp;
	private int statusCode;
	private String errorMessage;
	private String path;
	private Map<String, String> validationErrors;

	public APIErrorResponse(LocalDateTime timeStamp, int statusCode, String errorMessage) {
		this.timeStamp = timeStamp;
		this.statusCode = statusCode;
		this.errorMessage = errorMessage;
	}
}
