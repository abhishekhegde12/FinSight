package com.finsight.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.finsight.entity.TransactionType;

public class createTransactionRequest {
    private BigDecimal amount;
    private TransactionType transactionType;
    private String category;
    private String description;
    private LocalDate transactionDate;
}
