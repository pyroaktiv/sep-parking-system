package rs.ftn.sep.cryptoplugin.dto;

import java.math.BigInteger;

public record EthTransaction(
        String hash,
        String to,
        BigInteger value,
        String input,
        long timeStamp,
        int confirmations,
        int isError) {
}
