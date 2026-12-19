package io.breakmyprod.agent.infrastructure.adapter.in.rest;

public class OwnerOnlyException extends RuntimeException {

    public OwnerOnlyException() {
        super("Only the owner of this project can do that");
    }
}
