package com.takas.domain.trade;

/** TradeContractBuilder.build() doğrulaması başarısız olduğunda fırlatılır. */
public class InvalidContractException extends RuntimeException {
    public InvalidContractException(String message) { super(message); }
}
