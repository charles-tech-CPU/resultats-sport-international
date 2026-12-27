package com.charles.resultatssport.service;

/** Action impossible dans l'etat actuel (HTTP 409). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
