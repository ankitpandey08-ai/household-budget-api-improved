package com.household.budget;
import java.util.*;
import java.util.concurrent.*;
import java.time.LocalDate;
import java.math.BigDecimal;
public class BudgetPerformanceTest {
    static ExpenseRequest req(Long v){return new ExpenseRequest("Rice","Food",BigDecimal.TEN,LocalDate.of(2026,10,1),"",v);}
    public static void main(String[] args) throws Exception {
        System.out.println("JVM="+System.getProperty("java.version")+", OS="+System.getProperty("os.name")+", CPUs="+Runtime.getRuntime().availableProcessors());
        System.out.println("strategy,workload,trial,success,conflicts,ops_per_sec,mean_ms,p95_ms,success_p95_ms,conflict_p95_ms,target_pass");
        for(boolean shared:new boolean[]{false,true}) {
            for(String s:List.of("atomic","synchronized")) run(s,shared,2000,0);
            for(int trial=1;trial<=3;trial++) for(String s:trial%2==0?List.of("synchronized","atomic"):List.of("atomic","synchronized")) run(s,shared,10000,trial);
        }
    }
    static double p95(long[] a){if(a.length==0)return Double.NaN;Arrays.sort(a);return a[(int)Math.ceil(a.length*.95)-1]/1e6;}
    static void run(String strategy,boolean shared,int count,int trial)throws Exception {
        int workers=50; var s=new BudgetService(strategy); long[] ids=new long[workers]; for(int i=0;i<workers;i++)ids[i]=s.create(req(null)).id();
        long[] times=new long[count]; boolean[] ok=new boolean[count]; var pool=Executors.newFixedThreadPool(workers); var ready=new CountDownLatch(workers);var start=new CountDownLatch(1);var fs=new ArrayList<Future<?>>();
        try {for(int w=0;w<workers;w++){final int worker=w;fs.add(pool.submit(()->{ready.countDown();start.await();long id=ids[shared?0:worker];for(int i=worker;i<count;i+=workers){long begin=System.nanoTime();try{long v=s.get(id).version();s.update(id,req(v));ok[i]=true;}catch(VersionConflictException expected){}finally{times[i]=System.nanoTime()-begin;}}return null;}));}
            if(!ready.await(10,TimeUnit.SECONDS))throw new IllegalStateException("Workers not ready");long begin=System.nanoTime();start.countDown();for(var f:fs)f.get(60,TimeUnit.SECONDS);long elapsed=System.nanoTime()-begin;
            int success=0;for(boolean b:ok)if(b)success++;long versions=0;for(long id:ids)versions+=s.get(id).version()-1;if(versions!=success||(!shared&&success!=count))throw new AssertionError("Incorrect version totals");
            long[] good=new long[success],bad=new long[count-success];int g=0,b=0;for(int i=0;i<count;i++)if(ok[i])good[g++]=times[i];else bad[b++]=times[i];double mean=Arrays.stream(times).average().orElseThrow()/1e6;double p=p95(times);
            if(trial>0)System.out.printf(Locale.ROOT,"%s,%s,%d,%d,%d,%.2f,%.6f,%.6f,%.6f,%.6f,%s%n",strategy,shared?"shared":"independent",trial,success,count-success,count*1e9/elapsed,mean,p,p95(good),p95(bad),p<100);
        }finally{start.countDown();pool.shutdownNow();}
    }
}
