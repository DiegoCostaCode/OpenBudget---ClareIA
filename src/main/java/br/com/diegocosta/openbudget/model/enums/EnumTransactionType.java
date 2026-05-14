package br.com.diegocosta.openbudget.model.enums;

public enum EnumTransactionType {
    INCOME("income"),
    EXPENSE("expense");

    private final String transaction_type;

    EnumTransactionType(String transactionType){
        transaction_type = transactionType;
    }
}
