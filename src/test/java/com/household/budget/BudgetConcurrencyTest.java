package com.household.budget;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.util.concurrent.*;
import java.math.BigDecimal;
import java.time.*;
class BudgetConcurrencyTest {
    static ExpenseRequest request(Long v) { return new ExpenseRequest("Rice","Food",new BigDecimal("12.50"),LocalDate.of(2026,10,1),"",v); }
    static <T> List<T> parallel(int n, Callable<T> action) throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(n); CountDownLatch ready=new CountDownLatch(n), start=new CountDownLatch(1);
        try { List<Future<T>> fs=new ArrayList<>(); for(int i=0;i<n;i++) fs.add(pool.submit(()->{ready.countDown(); start.await(); return action.call();}));
            assertTrue(ready.await(10,TimeUnit.SECONDS)); start.countDown(); List<T> results=new ArrayList<>(); for(var f:fs) results.add(f.get(10,TimeUnit.SECONDS)); return results;
        } finally { start.countDown(); pool.shutdownNow(); }
    }
    @Test void baselineResurrection() throws Exception {
        // Exact original check-then-put sequence with a test-only scheduling hook.
        var map=new ConcurrentHashMap<Long,Expense>(); var e=new BudgetService("atomic").create(request(null)); map.put(e.id(),e);
        var checked=new CountDownLatch(1); var deleted=new CountDownLatch(1); var pool=Executors.newSingleThreadExecutor();
        try { var f=pool.submit(()->{assertTrue(map.containsKey(e.id())); checked.countDown(); assertTrue(deleted.await(5,TimeUnit.SECONDS)); map.put(e.id(),e); return null;});
            assertTrue(checked.await(5,TimeUnit.SECONDS)); map.remove(e.id()); deleted.countDown(); f.get(5,TimeUnit.SECONDS); assertTrue(map.containsKey(e.id()),"Baseline reproduces resurrection");
        } finally {deleted.countDown(); pool.shutdownNow();}
    }
    @Test void baselineLostUpdate() { var map=new ConcurrentHashMap<Long,Integer>(); map.put(1L,100); int a=map.get(1L),b=map.get(1L); map.put(1L,a+10); map.put(1L,b+20); assertEquals(120,map.get(1L).intValue()); }
    @Test void candidates() throws Exception {
        for(String strategy:List.of("atomic","synchronized")) {
            var s=new BudgetService(strategy); var e=s.create(request(null)); long id=e.id();
            var outcomes=parallel(20,()->{try{s.update(id,request(1L));return true;}catch(VersionConflictException ex){return false;}});
            assertEquals(1,outcomes.stream().filter(Boolean::booleanValue).count()); assertEquals(2,s.get(id).version());
            var before=s.get(id); assertThrows(IllegalArgumentException.class,()->s.update(id,new ExpenseRequest("","Food",BigDecimal.ZERO,LocalDate.now(),"",2L))); assertEquals(before,s.get(id));
            assertThrows(VersionConflictException.class,()->s.update(id,request(1L))); assertEquals(before,s.get(id));
            var ids=parallel(30,()->s.create(request(null)).id()); assertEquals(30,new HashSet<>(ids).size());
            assertEquals(31,s.list("food",YearMonth.of(2026,10)).size()); assertEquals(new BigDecimal("387.50"),s.summary(YearMonth.of(2026,10)).totalAmount());
            for(int i=0;i<30;i++){ long key=s.create(request(null)).id(); var pool=Executors.newFixedThreadPool(2); var start=new CountDownLatch(1);
                try {var u=pool.submit(()->{start.await();try{s.update(key,request(1L));}catch(ExpenseNotFoundException expected){}return null;}); var d=pool.submit(()->{start.await();s.delete(key);return null;});start.countDown();u.get(5,TimeUnit.SECONDS);d.get(5,TimeUnit.SECONDS);assertThrows(ExpenseNotFoundException.class,()->s.get(key));assertThrows(ExpenseNotFoundException.class,()->s.update(key,request(1L)));}finally{pool.shutdownNow();}
            }
        }
    }
}
