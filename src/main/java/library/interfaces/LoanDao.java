package main.java.library.interfaces;

import java.util.List;

import main.java.library.models.loans.Loan;
import main.java.library.models.loans.LoanStatus;

public interface LoanDao {
    Loan findById(int id);

    List<Loan> listAll();

    List<Loan> findByBorrowerId(int borrowerUserId);

    boolean checkOut(Loan loan);

    boolean returnBook(Loan loan, int receivedByStaffId);

    boolean isReturned(Loan loan);

    boolean isOverdue(Loan loan);

    LoanStatus getStatus(Loan loan);
}
