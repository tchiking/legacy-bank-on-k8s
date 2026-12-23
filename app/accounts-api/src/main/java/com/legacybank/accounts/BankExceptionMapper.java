package com.legacybank.accounts;

import jakarta.json.Json;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class BankExceptionMapper implements ExceptionMapper<BankException> {

    @Override
    public Response toResponse(BankException e) {
        Status status;
        if (e instanceof AccountNotFoundException) {
            status = Status.NOT_FOUND;
        } else if (e instanceof InsufficientFundsException) {
            status = Status.CONFLICT;
        } else {
            status = Status.BAD_REQUEST;
        }
        String body = Json.createObjectBuilder().add("error", e.getMessage()).build().toString();
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(body).build();
    }
}
