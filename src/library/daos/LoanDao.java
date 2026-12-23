package library.daos;

import java.time.LocalDateTime;

import library.models.loans.Loan;
import library.models.loans.LoanStatus;

public class LoanDao {
    private final Loan model = new Loan();

    public void checkOut() {
        // TODO: Implement check-out logic
    }

    public void returnBook() {
        // TODO: Implement return logic
    }

    public boolean isReturned() {
        return model.getReturnedAt() != null;
    }

    public boolean isOverdue() {
        return !isReturned() && LocalDateTime.now().isAfter(model.getDueAt());
    }

    public LoanStatus getStatus() {
        if (isReturned()) return LoanStatus.RETURNED;
        if (isOverdue()) return LoanStatus.OVERDUE;
        return LoanStatus.BORROWED;
    }
}
