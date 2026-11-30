package app.routia;

import android.content.Context;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Paid report state machine on an isolated database: queued -> counting -> sending -> complete/stopped.
 * reserved=0 means nothing was sent (unbilled); reserved>0 means the provider may have charged.
 * Uses a local fake transport only; no provider request is made.
 */
final class ReportBillingStateTest {
    private static final String DB="routia-billing-state-test.db";
    private int n;
    private void check(boolean value,String label){n++;if(!value)throw new AssertionError(label);}
    private static ReportBudget.Options approved(){return new ReportBudget.Options("gpt-6-luna",150,ReportDetail.BRIEF);}

    int run(Context c)throws Exception{
        c.deleteDatabase(DB);
        try(ReportStore db=new ReportStore(c,DB)){
            enqueueAndPick(db);
            happyPath(db);
            unbilledStops(db);
            billedStops(db);
            confirmedNoCharge(db);
            interruptedRecovery(db);
            cancellation(db);
            notices(db);
        }finally{c.deleteDatabase(DB);}
        inactiveSettingsNeverReachTransport(c);
        return n;
    }

    private void enqueueAndPick(ReportStore db){
        long automatic=db.enqueue(1,"2026-W01","QA","{}");
        ReportStore.Item a=db.item(automatic);
        check(a.state().equals("queued")&&a.reserved()==0&&a.estimated()==0&&!a.manual(),"new automatic report is queued and unbilled");
        check(db.enqueue(1,"2026-W01","changed","{\"x\":1}")==automatic,"one report per habit and week");
        check(db.item(automatic).goal().equals("QA"),"duplicate enqueue keeps the first snapshot");
        check(db.next(false)==null,"manual worker ignores automatic-only work");
        check(db.next(true).id()==automatic,"automatic worker picks queued work");
        check(db.enqueue(1,"2026-W01","QA","{}",true)==automatic&&db.item(automatic).manual(),"manual request upgrades the queued report");
        check(db.next(false).id()==automatic,"manual worker picks requested work");
        long later=db.enqueue(1,"2026-W02","QA","{}");
        check(db.next(true).id()==automatic,"oldest queued report runs first");
        check(db.claim(automatic),"queued report can be claimed");
        check(!db.claim(automatic),"a report is claimed only once");
        check(db.next(true).id()==later,"claimed report leaves the queue");
        db.stopCounting(automatic,"cleanup");db.stopCounting(later,"not counting");
        check(db.item(later).state().equals("queued"),"stopCounting ignores reports that are not counting");
        db.dropHabit(1);
        check(db.item(automatic)==null&&db.item(later)==null&&db.next(true)==null,"dropping a habit removes its reports");
    }

    private void happyPath(ReportStore db){
        long id=db.enqueue(2,"2026-W03","QA","{}");
        check(db.confirmManual(id,approved()),"unbilled queued report can be approved");
        ReportStore.Item item=db.item(id);
        check(item.manual()&&item.model().equals("gpt-6-luna")&&item.budget()==150&&item.detail().equals("brief"),"approval records model, cap and depth");
        check(!db.recordOptions(id,ReportBudget.defaults()),"options are recorded only while counting");
        check(!db.sending(id,10),"queued report cannot skip the token count");
        check(db.claim(id)&&db.recordOptions(id,ReportBudget.defaults()),"counting report records the options in force");
        check(db.item(id).model().equals(ReportBudget.MODEL)&&db.item(id).budget()==ReportBudget.LIMIT_YEN,"recorded options replace approval snapshot");
        check(db.sending(id,12.5),"counting report moves to sending with a reservation");
        check(db.item(id).state().equals("sending")&&db.item(id).reserved()==12.5,"reservation stored before the paid request");
        check(!db.sending(id,99),"reservation cannot be replaced");
        check(!db.recordOptions(id,approved()),"options are frozen once billed");
        check(!db.confirmManual(id,approved()),"sending report cannot be re-approved");
        check(!db.claim(id),"sending report cannot be claimed again");
        db.finish(id,"complete","{\"ok\":true}","",3.2);
        item=db.item(id);
        check(item.state().equals("complete")&&item.estimated()==3.2&&item.completedAt()>0&&item.reserved()==12.5,"completion keeps reservation and actual estimate");
        db.finish(id,"stopped","","late failure",9);
        check(db.item(id).state().equals("complete")&&db.item(id).result().equals("{\"ok\":true}")&&db.item(id).estimated()==3.2,"a completed report is never overwritten");
        check(!db.retryUnsent(id)&&!db.confirmManual(id,approved()),"completed report cannot be resent");
        db.cancelAllUnsent();
        check(db.item(id).state().equals("complete"),"cancellation never touches completed reports");
    }

    private void unbilledStops(ReportStore db){
        long id=db.enqueue(3,"2026-W04","QA","{}");
        check(db.claim(id),"claimed for preflight");
        db.stopCounting(id,"料金情報の更新が必要です");
        ReportStore.Item item=db.item(id);
        check(item.state().equals("stopped")&&item.reserved()==0&&item.problem().startsWith("料金情報"),"preflight stop is unbilled and explains why");
        check(!db.sending(id,10),"stopped report cannot be sent");
        check(db.retryUnsent(id)&&db.item(id).state().equals("queued")&&db.item(id).problem().isEmpty(),"unbilled stop can be retried");
        check(!db.retryUnsent(id),"retry only applies to stopped reports");
        check(db.claim(id),"retried report can be claimed");
        db.stopCounting(id,"again");
        check(db.confirmManual(id,approved())&&db.item(id).state().equals("queued")&&db.item(id).manual(),"unbilled stop can be re-approved with new options");
    }

    private void billedStops(ReportStore db){
        long id=db.enqueue(4,"2026-W05","QA","{}");
        check(db.claim(id)&&db.sending(id,20),"sent to the provider");
        db.stopCounting(id,"must not apply");
        check(db.item(id).state().equals("sending"),"stopCounting cannot cancel a sent request");
        db.finish(id,"stopped","","費用が発生している可能性",0);
        ReportStore.Item item=db.item(id);
        check(item.state().equals("stopped")&&item.reserved()==20,"failed paid request keeps its reservation");
        check(!db.retryUnsent(id),"possibly billed request is never retried automatically");
        check(!db.confirmManual(id,approved()),"possibly billed request cannot be re-approved");
        ReportStore.Item next=db.next(true);
        check(!db.claim(id)&&(next==null||next.id()!=id),"possibly billed request never re-enters the queue");
        db.cancelUnsent(4);db.cancelAllUnsent();
        check(db.item(id).problem().equals("費用が発生している可能性"),"cancellation keeps the billed failure reason");
    }

    /** The person's explicit "no charge on the usage page" confirmation is the only way to free an unconfirmed request. */
    private void confirmedNoCharge(ReportStore db){
        java.time.ZoneId zone=java.time.ZoneId.systemDefault();
        java.math.BigDecimal before=db.monthUsed(LocalDate.now(),zone);
        long id=db.enqueue(40,"2026-W20","QA","{}");
        check(!db.releaseUnconfirmed(id),"a queued report has nothing to release");
        check(db.claim(id)&&!db.releaseUnconfirmed(id),"a counting report has nothing to release");
        check(db.sending(id,20)&&!db.releaseUnconfirmed(id),"a request still being sent cannot be released");
        check(db.monthUsed(LocalDate.now(),zone).subtract(before).compareTo(new java.math.BigDecimal("20"))==0,"the reservation counts toward the month");
        db.finish(id,"stopped","","生成結果を確認できなかったため停止しました。",0);
        check(!db.confirmManual(id,approved()),"unconfirmed request cannot be re-approved before release");
        check(db.releaseUnconfirmed(id),"explicit confirmation releases an unconfirmed request");
        ReportStore.Item released=db.item(id);
        check(released.state().equals("stopped")&&released.reserved()==0&&released.estimated()==0&&released.result().isEmpty(),"released request is unbilled and has no review");
        check(db.monthUsed(LocalDate.now(),zone).compareTo(before)==0,"release frees the monthly reservation");
        check(!db.releaseUnconfirmed(id),"a released request cannot be released twice");
        check(db.next(true)==null||db.next(true).id()!=id,"release alone never queues the request again");
        check(db.confirmManual(id,approved())&&db.item(id).state().equals("queued")&&db.item(id).manual(),"after release the week needs a new fee confirmation");
        long complete=db.enqueue(40,"2026-W21","QA","{}");
        db.claim(complete);db.sending(complete,20);db.finish(complete,"complete","{}","",2);
        check(!db.releaseUnconfirmed(complete)&&db.item(complete).state().equals("complete"),"a saved review is never released");
        db.cancelUnsent(40);
    }

    private void interruptedRecovery(ReportStore db){
        long counting=db.enqueue(5,"2026-W06","QA","{}");db.claim(counting);
        long sending=db.enqueue(5,"2026-W07","QA","{}");db.claim(sending);db.sending(sending,30);
        long queued=db.enqueue(5,"2026-W08","QA","{}");
        db.recoverInterrupted();
        check(db.item(counting).state().equals("stopped")&&db.item(counting).reserved()==0,"interrupted preflight is stopped unbilled");
        check(db.item(sending).state().equals("stopped")&&db.item(sending).reserved()==30,"interrupted paid request is stopped with its reservation");
        check(db.item(queued).state().equals("queued"),"queued work survives restart");
        check(db.retryUnsent(counting),"interrupted preflight may be retried");
        check(!db.retryUnsent(sending),"interrupted paid request is never resent");
    }

    private void cancellation(ReportStore db){
        long queued=db.enqueue(6,"2026-W09","QA","{}");
        long counting=db.enqueue(6,"2026-W10","QA","{}");db.claim(counting);
        long sending=db.enqueue(6,"2026-W11","QA","{}");db.claim(sending);db.sending(sending,40);
        long other=db.enqueue(7,"2026-W09","QA","{}");
        db.cancelUnsent(6);
        check(db.item(queued).state().equals("stopped")&&db.item(counting).state().equals("stopped"),"turning a habit off stops its unbilled work");
        check(db.item(sending).state().equals("sending"),"turning a habit off cannot cancel a sent request");
        check(db.item(other).state().equals("queued"),"other habits keep their queue");
        check(!db.sending(counting,10),"cancelled preflight cannot be sent afterwards");
        db.cancelAllUnsent("key changed");
        check(db.item(other).state().equals("stopped")&&db.item(other).problem().equals("key changed"),"global cancel stops every unbilled report with the reason");
        check(db.item(sending).state().equals("sending"),"global cancel keeps sent requests");
    }

    private void notices(ReportStore db){
        LocalDate today=LocalDate.now();
        long automatic=db.enqueue(8,"2026-W12","QA","{}");
        long manual=db.enqueue(8,"2026-W13","QA","{}",true);
        long failed=db.enqueue(8,"2026-W14","QA","{}");
        db.finish(automatic,"complete","{}","",1);db.finish(manual,"complete","{}","",1);db.finish(failed,"stopped","","x",0);
        boolean seen=false;
        for(ReportStore.Item item:db.pendingNotices(today)){
            check(item.id()!=manual&&item.id()!=failed,"only finished automatic reports wait for a notice");
            if(item.id()==automatic)seen=true;
        }
        check(seen,"finished automatic report waits for a notice");
        check(db.claimNotice(automatic)&&!db.claimNotice(automatic),"a notice is delivered once");
        check(!db.claimNotice(manual)&&!db.claimNotice(failed),"manual and failed reports are not notified");
        db.releaseNotice(automatic);
        check(db.claimNotice(automatic),"a failed delivery can be retried");
        check(db.latestCompletedOn(8,today)!=null&&db.latestCompletedOn(8,today.minusDays(1))==null,"completion is dated for the hub");
    }

    /** With the feature off or no key, generation stops before any request, even the free token count. */
    private void inactiveSettingsNeverReachTransport(Context c)throws Exception{
        check(!ReportSettings.configured(c),"fresh QA app has no key");
        c.deleteDatabase(DB);
        try(ReportStore db=new ReportStore(c,DB)){
            long id=db.enqueue(9,"2026-W15","QA","{}");
            check(db.claim(id),"claimed while inactive");
            AtomicInteger calls=new AtomicInteger();
            ReportRunner.generate(c,db,db.item(id),(path,key,body)->{calls.incrementAndGet();throw new AssertionError("transport reached while inactive");});
            ReportStore.Item item=db.item(id);
            check(calls.get()==0,"inactive settings never reach the transport");
            check(item.state().equals("stopped")&&item.reserved()==0&&item.estimated()==0,"inactive generation stops unbilled");
            check(!item.problem().isEmpty()&&db.retryUnsent(id),"inactive stop explains itself and stays retryable");
        }finally{c.deleteDatabase(DB);}
    }
}
