package com.contactapp.contactmanager.config;

/** The token could not be checked because the user lookup failed. This is OUR problem, not a bad token. */
public class TokenCheckUnavailableException extends RuntimeException {

    public TokenCheckUnavailableException(Throwable cause) {
        super("Could not check the login token", cause);
    }
}
