package com.legacybank.accounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.enterprise.event.Event;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class TransferServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-20T10:15:30Z");

    private EntityManager em;
    private Event<TransferCompleted> completed;
    private TransferService service;
    private Account alice;
    private Account bob;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        em = mock(EntityManager.class);
        completed = mock(Event.class);
        service = new TransferService(em, completed, Clock.fixed(NOW, ZoneOffset.UTC));

        alice = new Account(1L, "alice", new BigDecimal("100.00"));
        bob = new Account(2L, "bob", new BigDecimal("50.00"));
        when(em.find(Account.class, 1L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(alice);
        when(em.find(Account.class, 2L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bob);

        // Play the database: give the persisted transfer an id.
        doAnswer(call -> {
            ((Transfer) call.getArgument(0)).id = 42L;
            return null;
        }).when(em).persist(any(Transfer.class));
    }

    @Test
    void movesMoneyAndFiresOneEvent() {
        Transfer transfer = service.transfer(1L, 2L, new BigDecimal("30.00"));

        assertEquals(new BigDecimal("70.00"), alice.getBalance());
        assertEquals(new BigDecimal("80.00"), bob.getBalance());

        ArgumentCaptor<Transfer> saved = ArgumentCaptor.forClass(Transfer.class);
        verify(em).persist(saved.capture());
        assertEquals(transfer, saved.getValue());
        assertEquals(1L, transfer.getFromAccount());
        assertEquals(2L, transfer.getToAccount());
        assertEquals(NOW, transfer.getCreatedAt());

        verify(completed).fire(new TransferCompleted(42L, 1L, 2L, new BigDecimal("30.00"), NOW));
    }

    @Test
    void canEmptyAnAccount() {
        service.transfer(2L, 1L, new BigDecimal("50.00"));

        assertEquals(new BigDecimal("0.00"), bob.getBalance());
        assertEquals(new BigDecimal("150.00"), alice.getBalance());
    }

    @Test
    void storesAmountsWithTwoDecimals() {
        Transfer transfer = service.transfer(1L, 2L, new BigDecimal("12.5"));

        assertEquals(new BigDecimal("12.50"), transfer.getAmount());
        assertEquals(new BigDecimal("87.50"), alice.getBalance());
    }

    @Test
    void locksAccountsInIdOrderWhateverTheDirection() {
        service.transfer(2L, 1L, new BigDecimal("10.00"));

        InOrder order = inOrder(em);
        order.verify(em).find(Account.class, 1L, LockModeType.PESSIMISTIC_WRITE);
        order.verify(em).find(Account.class, 2L, LockModeType.PESSIMISTIC_WRITE);
        assertEquals(new BigDecimal("40.00"), bob.getBalance());
        assertEquals(new BigDecimal("110.00"), alice.getBalance());
    }

    @Test
    void refusesInsufficientFundsAndChangesNothing() {
        assertThrows(InsufficientFundsException.class,
                () -> service.transfer(1L, 2L, new BigDecimal("100.01")));

        assertEquals(new BigDecimal("100.00"), alice.getBalance());
        assertEquals(new BigDecimal("50.00"), bob.getBalance());
        verify(em, never()).persist(any());
        verify(completed, never()).fire(any());
    }

    @Test
    void refusesUnknownAccount() {
        AccountNotFoundException e = assertThrows(AccountNotFoundException.class,
                () -> service.transfer(1L, 99L, new BigDecimal("10.00")));

        assertEquals("account 99 not found", e.getMessage());
        assertEquals(new BigDecimal("100.00"), alice.getBalance());
        verify(completed, never()).fire(any());
    }

    @Test
    void refusesTransferToSameAccount() {
        assertInvalid(1L, 1L, new BigDecimal("10.00"));
    }

    @Test
    void refusesMissingFields() {
        assertInvalid(null, 2L, new BigDecimal("10.00"));
        assertInvalid(1L, null, new BigDecimal("10.00"));
        assertInvalid(1L, 2L, null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-5.00", "0.001", "10.005"})
    void refusesBadAmounts(String amount) {
        assertInvalid(1L, 2L, new BigDecimal(amount));
    }

    private void assertInvalid(Long from, Long to, BigDecimal amount) {
        assertThrows(InvalidTransferException.class, () -> service.transfer(from, to, amount));
        verify(em, never()).find(eq(Account.class), anyLong(), any(LockModeType.class));
        verify(completed, never()).fire(any());
    }
}
