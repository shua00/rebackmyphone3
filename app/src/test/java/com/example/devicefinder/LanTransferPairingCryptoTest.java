package com.example.devicefinder;

import org.junit.Test;
import static org.junit.Assert.*;

public class LanTransferPairingCryptoTest {
    @Test public void bothRolesDeriveIdenticalPeerSecretAndSas() throws Exception {
        LanTransferPairingCrypto.Ephemeral a = LanTransferPairingCrypto.createEphemeral();
        LanTransferPairingCrypto.Ephemeral b = LanTransferPairingCrypto.createEphemeral();
        LanTransferPairingCrypto.Result left = LanTransferPairingCrypto.deriveAsInitiator(
                "peer-a", "peer-b", a, b.publicKey(), b.nonce());
        LanTransferPairingCrypto.Result right = LanTransferPairingCrypto.deriveAsResponder(
                "peer-a", "peer-b", b, a.publicKey(), a.nonce());
        assertArrayEquals(left.peerSecret, right.peerSecret);
        assertArrayEquals(left.transcriptHash, right.transcriptHash);
        assertEquals(left.shortAuthenticationCode, right.shortAuthenticationCode);
        assertEquals(32, left.peerSecret.length);
        assertEquals(6, left.shortAuthenticationCode.length());
    }

    @Test public void changedIdentityNonceOrEphemeralKeyChangesDerivedCredential() throws Exception {
        LanTransferPairingCrypto.Ephemeral a = LanTransferPairingCrypto.createEphemeral();
        LanTransferPairingCrypto.Ephemeral b = LanTransferPairingCrypto.createEphemeral();
        LanTransferPairingCrypto.Result baseline = LanTransferPairingCrypto.deriveAsInitiator(
                "peer-a", "peer-b", a, b.publicKey(), b.nonce());
        LanTransferPairingCrypto.Result changedIdentity = LanTransferPairingCrypto.deriveAsInitiator(
                "peer-x", "peer-b", a, b.publicKey(), b.nonce());
        byte[] changedNonce = b.nonce();
        changedNonce[0] ^= 1;
        LanTransferPairingCrypto.Result nonceMutation = LanTransferPairingCrypto.deriveAsInitiator(
                "peer-a", "peer-b", a, b.publicKey(), changedNonce);
        LanTransferPairingCrypto.Ephemeral other = LanTransferPairingCrypto.createEphemeral();
        LanTransferPairingCrypto.Result keyMutation = LanTransferPairingCrypto.deriveAsInitiator(
                "peer-a", "peer-b", a, other.publicKey(), b.nonce());
        assertFalse(java.util.Arrays.equals(baseline.peerSecret, changedIdentity.peerSecret));
        assertFalse(java.util.Arrays.equals(baseline.peerSecret, nonceMutation.peerSecret));
        assertFalse(java.util.Arrays.equals(baseline.peerSecret, keyMutation.peerSecret));
        assertNotEquals(baseline.shortAuthenticationCode, changedIdentity.shortAuthenticationCode);
    }

    @Test public void malformedExchangeAndSameIdentityAreRejected() throws Exception {
        LanTransferPairingCrypto.Ephemeral a = LanTransferPairingCrypto.createEphemeral();
        LanTransferPairingCrypto.Ephemeral b = LanTransferPairingCrypto.createEphemeral();
        try {
            LanTransferPairingCrypto.deriveAsInitiator("peer-a", "peer-a", a, b.publicKey(), b.nonce());
            fail("same peer identity must be rejected");
        } catch (IllegalArgumentException expected) { }
        try {
            LanTransferPairingCrypto.deriveAsInitiator("peer-a", "peer-b", a, new byte[8], b.nonce());
            fail("malformed public key must be rejected");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void currentJcaProviderRejectsNonP256AndNonEcRemotePublicKeys() throws Exception {
        LanTransferPairingCrypto.Ephemeral local = LanTransferPairingCrypto.createEphemeral();
        LanTransferPairingCrypto.Ephemeral remoteP256 = LanTransferPairingCrypto.createEphemeral();

        java.security.KeyPairGenerator ec = java.security.KeyPairGenerator.getInstance("EC");
        ec.initialize(new java.security.spec.ECGenParameterSpec("secp384r1"));
        byte[] p384Public = ec.generateKeyPair().getPublic().getEncoded();
        try {
            LanTransferPairingCrypto.deriveAsInitiator(
                    "peer-a", "peer-b", local, p384Public, remoteP256.nonce());
            fail("the current JCA provider must reject a P-384 public key for the P-256 pairing transcript");
        } catch (java.security.GeneralSecurityException expected) {
            assertNotNull(expected.getMessage());
        }

        java.security.KeyPairGenerator rsa = java.security.KeyPairGenerator.getInstance("RSA");
        rsa.initialize(2048);
        byte[] rsaPublic = rsa.generateKeyPair().getPublic().getEncoded();
        try {
            LanTransferPairingCrypto.deriveAsResponder(
                    "peer-a", "peer-b", local, rsaPublic, remoteP256.nonce());
            fail("an RSA SubjectPublicKeyInfo must not be accepted as an EC peer key");
        } catch (java.security.GeneralSecurityException expected) {
            assertNotNull(expected.getMessage());
        }

        byte[] malformedX509 = new byte[96];
        java.util.Arrays.fill(malformedX509, (byte) 0x5a);
        try {
            LanTransferPairingCrypto.deriveAsInitiator(
                    "peer-a", "peer-b", local, malformedX509, remoteP256.nonce());
            fail("malformed X.509 EC key encoding must be rejected");
        } catch (java.security.GeneralSecurityException expected) {
            assertNotNull(expected.getMessage());
        }
    }


}
