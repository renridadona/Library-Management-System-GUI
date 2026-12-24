package library.models.loans;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class FineAdjustment {
    private int id;
    private int fineId;
    private BigDecimal previousAmount;
    private BigDecimal newAmount;
    private int adjustedByStaffId;
    private LocalDateTime adjustedAt;
    private String reason;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getFineId() {
        return fineId;
    }

    public void setFineId(int fineId) {
        this.fineId = fineId;
    }

    public BigDecimal getPreviousAmount() {
        return previousAmount;
    }

    public void setPreviousAmount(BigDecimal previousAmount) {
        this.previousAmount = previousAmount;
    }

    public BigDecimal getNewAmount() {
        return newAmount;
    }

    public void setNewAmount(BigDecimal newAmount) {
        this.newAmount = newAmount;
    }

    public int getAdjustedByStaffId() {
        return adjustedByStaffId;
    }

    public void setAdjustedByStaffId(int adjustedByStaffId) {
        this.adjustedByStaffId = adjustedByStaffId;
    }

    public LocalDateTime getAdjustedAt() {
        return adjustedAt;
    }

    public void setAdjustedAt(LocalDateTime adjustedAt) {
        this.adjustedAt = adjustedAt;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}