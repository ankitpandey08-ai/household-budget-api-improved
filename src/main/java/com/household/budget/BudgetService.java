package com.household.budget;

import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class BudgetService {
    private final ExpenseStore expenses;
    public BudgetService(@org.springframework.beans.factory.annotation.Value("${budget.store:atomic}") String strategy) {
        expenses = switch(strategy) { case "atomic" -> new AtomicExpenseStore(); case "synchronized" -> new SynchronizedExpenseStore(); default -> throw new IllegalArgumentException("Unknown budget.store: "+strategy); };
    }
    private static void validate(ExpenseRequest r) {
        if(r==null || r.item()==null || r.item().isBlank() || r.item().length()>120 || r.category()==null || r.category().isBlank() || r.category().length()>60 || r.amount()==null || r.amount().compareTo(new BigDecimal("0.01"))<0 || r.expenseDate()==null || (r.notes()!=null && r.notes().length()>500)) throw new IllegalArgumentException("Invalid expense fields");
    }
    private final AtomicLong sequence = new AtomicLong(0);

    public Expense create(ExpenseRequest request) {
        validate(request);
        long id = sequence.incrementAndGet();
        Expense expense = new Expense(id, request.item().trim(), request.category().trim(),
                request.amount(), request.expenseDate(), request.notes() == null ? "" : request.notes().trim(), 1);
        expenses.insert(expense);
        return expense;
    }

    public List<Expense> list(String category, YearMonth month) {
        return expenses.snapshot().stream()
                .filter(e -> category == null || category.isBlank() || e.category().equalsIgnoreCase(category))
                .filter(e -> month == null || YearMonth.from(e.expenseDate()).equals(month))
                .sorted(Comparator.comparing(Expense::expenseDate).reversed().thenComparing(Expense::id, Comparator.reverseOrder()))
                .toList();
    }

    public Expense get(long id) {
        Expense e = expenses.get(id);
        if (e == null) throw new ExpenseNotFoundException(id);
        return e;
    }

    public Expense update(long id, ExpenseRequest request) {
        validate(request);
        if(request.expectedVersion()==null || request.expectedVersion()<1) throw new IllegalArgumentException("Positive expectedVersion is required for updates");
        return expenses.update(id,request);
    }

    public void delete(long id) { expenses.delete(id); }

    public BudgetSummary summary(YearMonth month) {
        List<Expense> selected = list(null, month);
        BigDecimal total = selected.stream().map(Expense::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        var byCategory = selected.stream().collect(java.util.stream.Collectors.groupingBy(
                Expense::category, java.util.TreeMap::new,
                java.util.stream.Collectors.reducing(BigDecimal.ZERO, Expense::amount, BigDecimal::add)));
        return new BudgetSummary(month == null ? "ALL" : month.toString(), selected.size(), total, byCategory);
    }
}
