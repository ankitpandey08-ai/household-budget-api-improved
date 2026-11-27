package com.household.budget;
import java.util.*;
final class SynchronizedExpenseStore implements ExpenseStore {
    private final Map<Long,Expense> data=new HashMap<>();
    public synchronized void insert(Expense e) { data.put(e.id(),e); }
    public synchronized Expense get(long id) { return data.get(id); }
    public synchronized Expense update(long id,ExpenseRequest r) {
        Expense next=ExpenseStore.replacement(id,data.get(id),r); data.put(id,next); return next;
    }
    public synchronized void delete(long id) { if(data.remove(id)==null) throw new ExpenseNotFoundException(id); }
    public synchronized List<Expense> snapshot() { return List.copyOf(data.values()); }
}
