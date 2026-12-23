package com.legacybank.accounts;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/transfers")
@RequestScoped
public class TransferResource {

    @Inject
    TransferService transfers;

    /** 201 with the committed transfer; 400 bad input, 404 unknown account, 409 insufficient funds. */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response create(TransferRequest request) {
        if (request == null) {
            throw new InvalidTransferException("request body is required");
        }
        Transfer transfer = transfers.transfer(request.from(), request.to(), request.amount());
        return Response.status(Response.Status.CREATED).entity(TransferCompleted.of(transfer)).build();
    }
}
