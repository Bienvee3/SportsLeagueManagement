package com.league.sportsleague.domain.exception;

/**
 * A well-formed request that breaks a rule of the sport or of the competition: a lineup with the wrong number of
 * starters, a substitution of a player who is not on the pitch, a shirt number already taken. The REST API
 * answers 422 (the data is syntactically fine but cannot be processed), unlike a malformed value (400) or a
 * request that clashes with the current state of the resource (409, {@link InvalidStateTransitionException}).
 *
 * <p>It extends {@link IllegalArgumentException} so callers that already handle that (the MVC controllers show
 * the message as a flash error) keep working unchanged.
 */
public class BusinessRuleViolationException extends IllegalArgumentException {

    public BusinessRuleViolationException(String message) {
        super(message);
    }
}
