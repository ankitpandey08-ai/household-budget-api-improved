package com.household.budget;
import java.util.List;
interface ExpenseStore {
    void insert(Expense e);
    Expense get(long id);
    Expense update(long id, ExpenseRequest request);
    void delete(long id);
    List<Expense> snapshot();
    static Expense replacement(long id, Expense old, ExpenseRequest r) {
        if (old == null) throw new ExpenseNotFoundException(id);
        if (r.expectedVersion() != old.version()) throw new VersionConflictException(r.expectedVersion(), old.version());
        return new Expense(id,r.item().trim(),r.category().trim(),r.amount(),r.expenseDate(),r.notes()==null?"":r.notes().trim(),Math.incrementExact(old.version()));
    }
}
