package br.com.diegocosta.openbudget.finance.model.enums;

public enum TransactionType {
    INCOME("income"),
    EXPENSE("expense");

    private final String value;

    TransactionType(String transactionType){
        value = transactionType;
    }
}
