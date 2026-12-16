package com.example.devicefinder;

import java.util.TreeSet;

/**
 * Reserves FIFO payload-dispatch order independently from route preparation.
 * Preparation may overlap; only the ticket at the head may enter the TX stage.
 */
final class LanChatTransmitOrderGate {
    private long nextReservedTicket;
    private long nextDispatchTicket;
    private final TreeSet<Long> completedOutOfOrder = new TreeSet<>();

    synchronized long reserve() {
        return nextReservedTicket++;
    }

    synchronized boolean awaitTurn(long ticket) {
        while (ticket == nextDispatchTicket && !completedOutOfOrder.contains(ticket)) {
            return true;
        }
        while (ticket > nextDispatchTicket && !completedOutOfOrder.contains(ticket)) {
            try {
                wait();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return ticket == nextDispatchTicket;
    }

    synchronized void complete(long ticket) {
        if (ticket < nextDispatchTicket) return;
        completedOutOfOrder.add(ticket);
        while (completedOutOfOrder.remove(nextDispatchTicket)) {
            nextDispatchTicket++;
        }
        notifyAll();
    }
}
