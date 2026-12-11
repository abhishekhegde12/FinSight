package com.finsight.service;

import java.util.List;

import org.springframework.stereotype.Service;
import com.finsight.repository.TransactionRepository;
import com.finsight.entity.Transaction;

@Service 
public class TransactionService {
    private final TransactionRepository tranRepo;

    public TransactionService(TransactionRepository tranRepo) {
        this.tranRepo = tranRepo;
    }

    public List<Transaction> getAllTransactions() {
        return tranRepo.findAll();
    }
    public List<Transaction> getTransactionsByUserId(Long userId) {
        return tranRepo.findByUser_UserId(userId);
    }
}
