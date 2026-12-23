package com.spring.globalexceptionhandler;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.spring.apierrorresponse.APIErrorResponse;
import com.spring.apierrorresponse.DuplicateResourceException;
import com.spring.apierrorresponse.ResourceNotFoundException;

import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<APIErrorResponse> handleValidationException(
			MethodArgumentNotValidException ex, HttpServletRequest request) {
		Map<String, String> errors = new HashMap<>();
		ex.getBindingResult().getAllErrors().forEach(error -> {
			String fieldName = (error instanceof FieldError fe) ? fe.getField() : error.getObjectName();
			errors.put(fieldName, error.getDefaultMessage());
		});
		log.warn("Validation failed on {}: {}", request.getRequestURI(), errors);

		APIErrorResponse response = APIErrorResponse.builder()
				.timeStamp(LocalDateTime.now())
				.statusCode(HttpStatus.BAD_REQUEST.value())
				.errorMessage("Validation failed")
				.path(request.getRequestURI())
				.validationErrors(errors)
				.build();

		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<APIErrorResponse> handleConstraintViolation(
			ConstraintViolationException ex, HttpServletRequest request) {
		Map<String, String> errors = new HashMap<>();
		ex.getConstraintViolations().forEach(cv -> errors.put(cv.getPropertyPath().toString(), cv.getMessage()));
		log.warn("Constraint violation on {}: {}", request.getRequestURI(), errors);

		APIErrorResponse response = APIErrorResponse.builder()
				.timeStamp(LocalDateTime.now())
				.statusCode(HttpStatus.BAD_REQUEST.value())
				.errorMessage("Constraint violation")
				.path(request.getRequestURI())
				.validationErrors(errors)
				.build();

		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
	}

	@ExceptionHandler(ResourceNotFoundException.class)
	public ResponseEntity<APIErrorResponse> handleResourceNotFound(
			ResourceNotFoundException ex, HttpServletRequest request) {
		log.warn("Resource not found on {}: {}", request.getRequestURI(), ex.getMessage());
		APIErrorResponse response = APIErrorResponse.builder()
				.timeStamp(LocalDateTime.now())
				.statusCode(HttpStatus.NOT_FOUND.value())
				.errorMessage(ex.getMessage())
				.path(request.getRequestURI())
				.build();
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
	}

	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<APIErrorResponse> handleNoResourceFound(
			NoResourceFoundException ex, HttpServletRequest request) {
		log.warn("Endpoint not found: {}", request.getRequestURI());
		APIErrorResponse response = APIErrorResponse.builder()
				.timeStamp(LocalDateTime.now())
				.statusCode(HttpStatus.NOT_FOUND.value())
				.errorMessage("Endpoint not found: " + request.getRequestURI())
				.path(request.getRequestURI())
				.build();
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
	}

	@ExceptionHandler({ DuplicateResourceException.class, DataIntegrityViolationException.class })
	public ResponseEntity<APIErrorResponse> handleConflict(
			Exception ex, HttpServletRequest request) {
		String message = (ex instanceof DuplicateResourceException)
				? ex.getMessage()
				: "Resource conflict or duplicate unique field";
		log.warn("Conflict on {}: {}", request.getRequestURI(), message);
		APIErrorResponse response = APIErrorResponse.builder()
				.timeStamp(LocalDateTime.now())
				.statusCode(HttpStatus.CONFLICT.value())
				.errorMessage(message)
				.path(request.getRequestURI())
				.build();
		return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
	}

	@ExceptionHandler({ ObjectOptimisticLockingFailureException.class, OptimisticLockException.class })
	public ResponseEntity<APIErrorResponse> handleOptimisticLock(
			Exception ex, HttpServletRequest request) {
		log.warn("Optimistic locking conflict on {}: {}", request.getRequestURI(), ex.getMessage());
		APIErrorResponse response = APIErrorResponse.builder()
				.timeStamp(LocalDateTime.now())
				.statusCode(HttpStatus.CONFLICT.value())
				.errorMessage("Concurrent modification detected: the resource was updated by another request. Please refresh and retry.")
				.path(request.getRequestURI())
				.build();
		return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
	}

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<APIErrorResponse> handleIllegalArgument(
			IllegalArgumentException ex, HttpServletRequest request) {
		log.warn("Bad request on {}: {}", request.getRequestURI(), ex.getMessage());
		APIErrorResponse response = APIErrorResponse.builder()
				.timeStamp(LocalDateTime.now())
				.statusCode(HttpStatus.BAD_REQUEST.value())
				.errorMessage(ex.getMessage())
				.path(request.getRequestURI())
				.build();
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
	}

	@ExceptionHandler(BadCredentialsException.class)
	public ResponseEntity<APIErrorResponse> handleBadCredentials(
			BadCredentialsException ex, HttpServletRequest request) {
		log.warn("Authentication failed on {}", request.getRequestURI());
		APIErrorResponse response = APIErrorResponse.builder()
				.timeStamp(LocalDateTime.now())
				.statusCode(HttpStatus.UNAUTHORIZED.value())
				.errorMessage("Invalid username or password")
				.path(request.getRequestURI())
				.build();
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<APIErrorResponse> handleAccessDenied(
			AccessDeniedException ex, HttpServletRequest request) {
		log.warn("Access denied on {}", request.getRequestURI());
		APIErrorResponse response = APIErrorResponse.builder()
				.timeStamp(LocalDateTime.now())
				.statusCode(HttpStatus.FORBIDDEN.value())
				.errorMessage("You do not have permission to perform this action")
				.path(request.getRequestURI())
				.build();
		return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<APIErrorResponse> handleGenericException(
			Exception ex, HttpServletRequest request) {
		log.error("Unhandled error on {}", request.getRequestURI(), ex);
		APIErrorResponse response = APIErrorResponse.builder()
				.timeStamp(LocalDateTime.now())
				.statusCode(HttpStatus.INTERNAL_SERVER_ERROR.value())
				.errorMessage("An unexpected internal error occurred")
				.path(request.getRequestURI())
				.build();
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
	}
}
