package com.finsight.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import com.finsight.repository.TransactionRepository;
import com.finsight.repository.UserRepository;

import org.springframework.lang.NonNull;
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

    @NonNull
    private Transaction getTransactionById(Long transactionId) {
        if(transactionId == null || transactionId <= 0)
            throw new IllegalArgumentException("Invalid Transaction ID: ");
        return Objects.requireNonNull( tranRepo.findById(transactionId).orElseThrow( () -> new IllegalArgumentException("Transaction Not Found: "+ transactionId)));
    }

    private void validateTransactionOwnership(Long userId, Transaction transaction) {
        if(! transaction.getUser().getUserId().equals(userId))
            throw new IllegalArgumentException("User- "+userId+" is not Authorized for respective Transaction");
    }

    @Transactional
    public Transaction updateTransaction(Long userId, Long transactionId, Transaction updateTransaction) {
        Transaction extTransaction = getTransactionById(transactionId);

        validateTransactionOwnership(userId, extTransaction);
        if(updateTransaction.getAmount() != null && updateTransaction.getAmount().compareTo(BigDecimal.ZERO) > 0) 
            extTransaction.setAmount(updateTransaction.getAmount());
        if(updateTransaction.getDescription() != null && ! updateTransaction.getDescription().isBlank())
            extTransaction.setDescription(updateTransaction.getDescription());
        if(updateTransaction.getTransactionDate() != null)
            extTransaction.setTransactionDate(updateTransaction.getTransactionDate());
        
        return extTransaction;
    }

    @Transactional 
    public void deleteTransaction(Long userId, Long transactionId) {
        Transaction transaction = getTransactionById(transactionId);
        validateTransactionOwnership(userId, transaction);
        tranRepo.delete(transaction);
    }
}

