package com.legacybank.accounts;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.Clock;

@ApplicationScoped
public class TransferService {

    static final int MAX_SCALE = 2;

    @PersistenceContext(unitName = "bank")
    EntityManager em;

    @Inject
    Event<TransferCompleted> completed;

    Clock clock = Clock.systemUTC();

    TransferService() {
        // for CDI
    }

    TransferService(EntityManager em, Event<TransferCompleted> completed, Clock clock) {
        this.em = em;
        this.completed = completed;
        this.clock = clock;
    }

    /**
     * Moves {@code amount} from one account to the other in one transaction.
     * Any exception rolls the whole transfer back, and then no event is published.
     */
    @Transactional
    public Transfer transfer(Long from, Long to, BigDecimal amount) {
        validate(from, to, amount);
        BigDecimal value = amount.setScale(MAX_SCALE); // exact: validate() refused more decimals

        // Lock both rows in id order, so two opposite transfers can't deadlock.
        Account first = lock(Math.min(from, to));
        Account second = lock(Math.max(from, to));
        Account source = first.getId().equals(from) ? first : second;
        Account target = source == first ? second : first;

        source.debit(value);
        target.credit(value);

        Transfer transfer = new Transfer(from, to, value, clock.instant());
        em.persist(transfer); // IDENTITY id: the row is inserted now, so the id is set

        // Transactional observers (TransferEventPublisher) only run if the commit succeeds.
        completed.fire(TransferCompleted.of(transfer));
        return transfer;
    }

    private static void validate(Long from, Long to, BigDecimal amount) {
        if (from == null || to == null || amount == null) {
            throw new InvalidTransferException("from, to and amount are required");
        }
        if (from.equals(to)) {
            throw new InvalidTransferException("from and to must be different accounts");
        }
        if (amount.signum() <= 0) {
            throw new InvalidTransferException("amount must be positive");
        }
        if (amount.stripTrailingZeros().scale() > MAX_SCALE) {
            throw new InvalidTransferException("amount has more than " + MAX_SCALE + " decimals");
        }
    }

    private Account lock(long id) {
        Account account = em.find(Account.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (account == null) {
            throw new AccountNotFoundException(id);
        }
        return account;
    }
}
