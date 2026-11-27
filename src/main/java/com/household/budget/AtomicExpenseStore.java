package com.household.budget;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
final class AtomicExpenseStore implements ExpenseStore {
    private final ConcurrentHashMap<Long,Expense> data=new ConcurrentHashMap<>();
    public void insert(Expense e) { data.put(e.id(),e); }
    public Expense get(long id) { return data.get(id); }
    public Expense update(long id,ExpenseRequest r) { return data.compute(id,(k,old)->ExpenseStore.replacement(k,old,r)); }
    public void delete(long id) { if(data.remove(id)==null) throw new ExpenseNotFoundException(id); }
    public List<Expense> snapshot() { return List.copyOf(data.values()); }
}
