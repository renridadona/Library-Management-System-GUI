package main.java.library.interfaces;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import main.java.library.models.loans.Fine;
import main.java.library.models.loans.FineAdjustment;
import main.java.library.models.loans.PaymentMethod;

public interface FineDao extends CrudService<Fine> {
    List<Fine> findByLoanId(int loanId);

    List<Fine> findByBorrowerId(int borrowerUserId);

    Fine calculateOverdueForLoan(int actorUserId, int loanId, LocalDateTime calculatedAt);

    List<Fine> calculateAllOverdue(int actorUserId, LocalDateTime calculatedAt);

    boolean adjustUnpaidFine(int actorUserId, int fineId, BigDecimal newAmount, String reason);

    List<FineAdjustment> findAdjustmentsByFineId(int fineId);

    boolean markPaid(int actorUserId, int fineId, PaymentMethod paymentMethod, LocalDateTime paidAt);
}
