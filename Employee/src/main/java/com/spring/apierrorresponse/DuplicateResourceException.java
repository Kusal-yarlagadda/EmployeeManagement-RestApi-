package com.spring.apierrorresponse;

public class DuplicateResourceException extends RuntimeException {
	public DuplicateResourceException(String msg) {
		super(msg);
	}
}
