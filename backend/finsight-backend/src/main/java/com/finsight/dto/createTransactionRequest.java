package com.finsight.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.finsight.entity.TransactionType;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class CreateTransactionRequest {
    @NotNull
    @Positive
    @Digits(integer = 8, fraction = 2)
    private BigDecimal amount;
    
    @NotNull
    private TransactionType type;
    
    @NotBlank
    @Size(max = 50)
    private String category;
    
    @Size(max = 255)
    private String description;
    
    @NotNull
    private LocalDate transactionDate;
}
