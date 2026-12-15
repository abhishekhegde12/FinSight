package com.finsight.service;

import java.util.List;

import org.springframework.stereotype.Service;
import com.finsight.repository.TransactionRepository;
import com.finsight.repository.UserRepository;

import jakarta.transaction.Transactional;

import com.finsight.entity.Transaction;
import com.finsight.entity.User;

@Service 
public class TransactionService {
    private final TransactionRepository tranRepo;
    private final UserRepository userRepo;

    public TransactionService(TransactionRepository tranRepo, UserRepository userRepo) {
        this.tranRepo = tranRepo;
        this.userRepo = userRepo;
    }

    public List<Transaction> getAllTransactions() {
        return tranRepo.findAll();
    }
    public List<Transaction> getTransactionsByUserId(Long userId) {
        return tranRepo.findByUser_UserId(userId);
    }
    @Transactional
    public Transaction createTransaction(Long userId, Transaction transaction) {
        User user = getUserById(userId);
        transaction.setUser(user);
        return tranRepo.save(transaction);
    }
    private User getUserById(Long userId) {
        if(userId == null || userId <= 0)
            throw new IllegalArgumentException("Invalid User ID: ");
        return userRepo.findById(userId).orElseThrow(() -> new IllegalArgumentException("User Not Found: "+userId));    
    }

    private Transaction getTransactionById(Long transactionId) {
        if(transactionId == null || transactionId <= 0)
            throw new IllegalArgumentException("Invalid Transaction ID: ");
        return tranRepo.findById(transactionId).orElseThrow( () -> new IllegalArgumentException("Transaction Not Found: "+ transactionId));
    }

}
