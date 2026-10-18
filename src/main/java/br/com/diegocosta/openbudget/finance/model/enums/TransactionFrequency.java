package br.com.diegocosta.openbudget.finance.model.enums;

public enum TransactionFrequency {

    DAILY("daily"),
    WEEKLY("weekly"),
    MONTHLY("monthly"),
    YEARLY("yearly");

    private final String value;

    TransactionFrequency(String value){
        this.value = value;
    }
}
