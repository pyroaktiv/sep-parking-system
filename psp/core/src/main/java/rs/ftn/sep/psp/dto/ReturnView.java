package rs.ftn.sep.psp.dto;

import java.util.UUID;

/**
 * Povratna stranica posle banke: dok status nije konačan merchantUrl je prazan, a errorUrl je
 * adresa na koju se kupac šalje ako konačan status ne stigne na vreme.
 */
public record ReturnView(UUID transactionId, String status, String merchantUrl, String errorUrl) {
}
