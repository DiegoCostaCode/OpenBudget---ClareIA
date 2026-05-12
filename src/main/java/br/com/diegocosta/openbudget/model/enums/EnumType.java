package br.com.diegocosta.openbudget.model.enums;

public enum EnumType {
    INCOME("income"),
    EXPENSE("expense");

    private final String transaction_type;

    EnumType(String transactionType){
        transaction_type = transactionType;
    }
}
