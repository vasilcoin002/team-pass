package com.example.teampass.model.department;

import com.example.teampass.exception.InsufficientBudgetException;
import com.example.teampass.exception.InvalidBudgetException;
import com.example.teampass.model.BaseEntity;
import com.example.teampass.model.product.Currency;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "department_monthly_budgets",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_budget_dept_year_month",
                columnNames = {"department_id", "budget_year", "budget_month"}
        )
)
@Getter
@Setter
@NoArgsConstructor
public class DepartmentMonthlyBudget extends BaseEntity {

    @ManyToOne
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    final static Currency currency = Currency.CZK;
    @Column(name = "budget_limit", nullable = false, precision = 12, scale = 2)
    private BigDecimal limit;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal spent;

    @Column(nullable = false)
    private int budgetYear;
    @Column(nullable = false)
    private int budgetMonth;


    @Builder
    public DepartmentMonthlyBudget(Department department, BigDecimal limit, BigDecimal spent) {
        this.department = department;
        this.limit = limit;
        setSpent(spent);

        LocalDateTime now = LocalDateTime.now();
        this.budgetYear = now.getYear();
        this.budgetMonth = now.getMonthValue();
    }

    public void setSpent(BigDecimal spent) {
        if (spent == null || spent.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidBudgetException("Spent " + spent + " < 0 cannot be set. Value must be positive");
        }

        this.spent = spent;
    }

    public void allocate(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Amount " + amount + " <= 0 cannot be allocated to budget. Value must be positive"
            );
        }

        if (spent.add(amount).compareTo(limit) > 0) {
            throw new InsufficientBudgetException(
                    "Amount " + amount + " cannot be allocated to budget, budget is insufficient. "
                    + "Current budget limit: " + limit + ", current spent: " + spent
            );
        }

        this.spent = spent.add(amount);
    }

    public void refund(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Amount " + amount + " <= 0 cannot be refunded from budget. Value must be positive"
            );
        }

        if (spent.subtract(amount).compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidBudgetException(
                    "Amount " + amount + " cannot be refunded from budget, budget will become negative. "
                    + " Current spent: " + spent + ", current budget limit: " + limit
            );
        }

        this.spent = spent.subtract(amount);
    }
}
