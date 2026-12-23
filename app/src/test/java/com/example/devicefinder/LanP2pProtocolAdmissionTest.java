package com.example.devicefinder;

import org.junit.Test;

import static org.junit.Assert.*;

public class LanP2pProtocolAdmissionTest {
    @Test
    public void worstCaseFragmentEnvelopeFitsUdpLimitWithoutPacketAuthentication() {
        int encodedBytes = LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                "device-peer-123", "550e8400-e29b-41d4-a716-446655440000");
        assertTrue(encodedBytes > 0);
        assertTrue(encodedBytes <= LanP2pProtocol.MAX_DATAGRAM_BYTES);
    }

    @Test
    public void maximumSenderIdentityAndTargetIdentityAreBudgeted() {
        int encodedBytes = LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                LanP2pProtocol.maxPeerIdBudgetProbe(), "message-id");
        assertTrue(encodedBytes <= LanP2pProtocol.MAX_DATAGRAM_BYTES);
    }

    @Test
    public void oversizedMessageIdentifierCannotPassFragmentEnvelopeAdmission() {
        StringBuilder oversizedId = new StringBuilder();
        for (int i = 0; i < 2000; i++) oversizedId.append('m');
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                        "device-peer-123", oversizedId.toString()));
    }

    @Test
    public void invalidUnicodeMessageIdentifierCannotPassFragmentEnvelopeAdmission() {
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                        "device-peer-123", String.valueOf((char) 0xD800)));
    }

    @Test
    public void invalidSenderIdentityCannotPassFragmentEnvelopeAdmission() {
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                        "invalid\npeer", "message-id"));
    }
}
