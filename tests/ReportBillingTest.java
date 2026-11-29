import app.routia.*;
import java.math.*;
import java.time.*;

/** Boundaries that decide whether a paid report may start and how much it may reserve. */
public final class ReportBillingTest {
    static int checks;
    static void check(boolean value,String label){checks++;if(!value)throw new AssertionError(label);}
    interface Call {void run();}
    static String rejection(Call call,String label){
        try{call.run();}catch(IllegalArgumentException expected){checks++;return expected.getMessage();}
        throw new AssertionError(label);
    }
    static final String STALE="料金情報の更新が必要です",TOO_LARGE="記録が多いため",TOO_SMALL="このモデルと記録量では上限内で生成できません";

    public static void main(String[] args){
        priceCheckWindow();
        inputBounds();
        capsAndModels();
        reservationShape();
        costEstimates();
        System.out.println("PASS "+checks+" paid report billing state assertions");
    }

    /** Paid generation is allowed from PRICE_CHECKED through 30 days later, inclusive, and hard-stops outside. */
    static void priceCheckWindow(){
        LocalDate checked=LocalDate.parse(ReportBudget.PRICE_CHECKED);
        for(int day=0;day<=30;day++){
            ReportBudget.Reservation r=ReportBudget.reserve(1000,checked.plusDays(day));
            check(r.maxOutput()>0,"price check valid on day "+day);
        }
        check(rejection(()->ReportBudget.reserve(1000,checked.minusDays(1)),"day before price check accepted").startsWith(STALE),"clock before price check stops paid generation");
        check(rejection(()->ReportBudget.reserve(1000,checked.plusDays(31)),"day 31 accepted").startsWith(STALE),"price check expires after 30 days");
        check(rejection(()->ReportBudget.reserve(1000,checked.plusYears(1)),"far future accepted").startsWith(STALE),"long stale price stops paid generation");
        // The stale-price stop wins over every other rejection so the user is told to refresh prices first.
        check(rejection(()->ReportBudget.reserve(ReportBudget.INPUT_LIMIT+1,checked.plusDays(31)),"stale oversized accepted").startsWith(STALE),"stale price reported before oversized input");
        check(rejection(()->ReportBudget.reserve(new ReportBudget.Options("gpt-6-astra",100),ReportBudget.INPUT_LIMIT,checked.minusDays(1)),"stale small cap accepted").startsWith(STALE),"stale price reported before insufficient cap");
        for(ReportBudget.Model m:ReportBudget.MODELS){
            ReportBudget.Options o=new ReportBudget.Options(m.id(),ReportBudget.MAX_YEN);
            check(rejection(()->ReportBudget.reserve(o,1000,checked.plusDays(31)),"stale model accepted").startsWith(STALE),"every model stops on stale price: "+m.id());
            check(ReportBudget.reserve(o,1000,checked.plusDays(30)).maxOutput()>0,"every model valid on last day: "+m.id());
        }
    }

    static void inputBounds(){
        LocalDate today=LocalDate.parse(ReportBudget.PRICE_CHECKED);
        check(ReportBudget.reserve(1,today).maxOutput()==ReportBudget.DESIRED_OUTPUT,"one input token accepted");
        check(ReportBudget.reserve(ReportBudget.INPUT_LIMIT,today).maxOutput()==ReportBudget.DESIRED_OUTPUT,"input limit accepted");
        check(rejection(()->ReportBudget.reserve(ReportBudget.INPUT_LIMIT+1,today),"input above limit accepted").startsWith(TOO_LARGE),"input above limit rejected before payment");
        rejection(()->ReportBudget.reserve(0,today),"zero input accepted");
        rejection(()->ReportBudget.reserve(-1,today),"negative input accepted");
        rejection(()->ReportBudget.reserve(Integer.MAX_VALUE,today),"huge input accepted");
    }

    static void capsAndModels(){
        LocalDate today=LocalDate.parse(ReportBudget.PRICE_CHECKED);
        int valid=0;
        for(int limit=0;limit<=1100;limit+=25){
            final int yen=limit;
            boolean expected=limit>=ReportBudget.MIN_YEN&&limit<=ReportBudget.MAX_YEN&&(limit-ReportBudget.MIN_YEN)%ReportBudget.STEP_YEN==0;
            if(expected){new ReportBudget.Options(ReportBudget.MODEL,yen);valid++;checks++;}
            else rejection(()->new ReportBudget.Options(ReportBudget.MODEL,yen),"invalid cap accepted: "+yen);
        }
        check(valid==19,"exactly nineteen selectable caps");
        rejection(()->new ReportBudget.Options("",300),"blank model accepted");
        try{new ReportBudget.Options(ReportBudget.MODEL,300,null);throw new AssertionError("missing detail accepted");}catch(NullPointerException expected){checks++;}
        check(ReportBudget.defaults().equals(new ReportBudget.Options(ReportBudget.MODEL,ReportBudget.LIMIT_YEN,ReportDetail.STANDARD)),"defaults are Sol, 300 yen, standard");
        check(ReportBudget.reserve(5000,today).equals(ReportBudget.reserve(ReportBudget.defaults(),5000,today)),"short reserve uses defaults");

        for(ReportBudget.Model m:ReportBudget.MODELS)for(int limit=ReportBudget.MIN_YEN;limit<=ReportBudget.MAX_YEN;limit+=ReportBudget.STEP_YEN){
            ReportBudget.Options options=new ReportBudget.Options(m.id(),limit);
            int previousOutput=Integer.MAX_VALUE;boolean rejected=false;
            for(int input=1;input<=ReportBudget.INPUT_LIMIT;input+=(input<100?1:97)){
                try{
                    ReportBudget.Reservation r=ReportBudget.reserve(options,input,today);
                    check(!rejected,"more input never re-enables a rejected combination: "+m.id()+" "+limit);
                    check(r.maxOutput()<=previousOutput,"output allowance never grows with more input");
                    check(r.reservedYen().compareTo(new BigDecimal(limit))<=0,"reservation within selected cap");
                    previousOutput=r.maxOutput();
                }catch(IllegalArgumentException e){
                    check(e.getMessage().startsWith(TOO_SMALL),"insufficient budget names model or cap");
                    check(ReportBudget.ceiling(m.id(),input,6000).compareTo(new BigDecimal(limit))>0||minOutputDoesNotFit(m,limit,input),"only insufficient budgets rejected");
                    rejected=true;
                }
            }
            // A larger cap never lowers the output allowance for the same model and input.
            if(limit<ReportBudget.MAX_YEN)for(int input:new int[]{1,4000,8000,16000}){
                Integer lower=output(options,input,today),higher=output(new ReportBudget.Options(m.id(),limit+ReportBudget.STEP_YEN),input,today);
                check(lower==null||(higher!=null&&higher>=lower),"raising cap never reduces allowance: "+m.id()+" "+limit+" "+input);
            }
        }
        // Astra at the smallest cap: the first rejected input is exactly where 6,000 output tokens no longer fit.
        ReportBudget.Options astra=new ReportBudget.Options("gpt-6-astra",ReportBudget.MIN_YEN);
        int lastAccepted=0;
        for(int input=1;input<=ReportBudget.INPUT_LIMIT;input++){if(output(astra,input,today)==null)break;lastAccepted=input;}
        check(lastAccepted>0&&lastAccepted<ReportBudget.INPUT_LIMIT,"Astra 100 yen has a reachable input boundary");
        check(output(astra,lastAccepted,today)>=6000&&output(astra,lastAccepted+1,today)==null,"boundary keeps the 6,000 token floor");
        check(output(new ReportBudget.Options("gpt-6-luna",ReportBudget.MIN_YEN),ReportBudget.INPUT_LIMIT,today)==ReportBudget.DESIRED_OUTPUT,"Luna minimum cap still allows full output");
    }
    static boolean minOutputDoesNotFit(ReportBudget.Model m,int limit,int input){
        BigDecimal usd=new BigDecimal(limit).divide(ReportBudget.YEN_PER_USD.multiply(ReportBudget.MARGIN),16,RoundingMode.DOWN);
        BigDecimal need=m.write().multiply(new BigDecimal(input)).add(m.output().multiply(new BigDecimal(6000))).divide(new BigDecimal(1000000));
        return need.compareTo(usd)>0;
    }
    static Integer output(ReportBudget.Options o,int input,LocalDate day){
        try{return ReportBudget.reserve(o,input,day).maxOutput();}catch(IllegalArgumentException e){return null;}
    }

    static void reservationShape(){
        LocalDate today=LocalDate.parse(ReportBudget.PRICE_CHECKED);
        for(ReportBudget.Model m:ReportBudget.MODELS)for(int limit:new int[]{100,300,1000})for(int input:new int[]{1,2500,8000,16000}){
            Integer out=output(new ReportBudget.Options(m.id(),limit),input,today);if(out==null)continue;
            ReportBudget.Reservation r=ReportBudget.reserve(new ReportBudget.Options(m.id(),limit),input,today);
            check(r.reservedYen().equals(ReportBudget.ceiling(m.id(),input,r.maxOutput())),"reservation is the worst-case ceiling for the granted output");
            check(r.maxOutput()>=6000&&r.maxOutput()<=ReportBudget.DESIRED_OUTPUT,"granted output stays in the 6,000-20,000 band");
            check(r.reservedYen().scale()==2,"reserved yen kept to sen precision");
        }
    }

    static void costEstimates(){
        for(ReportBudget.Model m:ReportBudget.MODELS)for(int input:new int[]{0,1,999,16000})for(int output:new int[]{0,1,6000,20000}){
            BigDecimal ceiling=ReportBudget.ceiling(m.id(),input,output);
            BigDecimal previous=null;
            for(int writes:new int[]{0,input/2,input}){
                BigDecimal estimate=ReportBudget.estimate(m.id(),input,output,writes);
                check(estimate.compareTo(ceiling)<=0,"actual cost never exceeds reserved ceiling");
                check(previous==null||estimate.compareTo(previous)>=0,"more cache writes never lower the estimate");
                check(estimate.signum()>=0,"estimate never negative");
                previous=estimate;
            }
            check(ReportBudget.estimate(m.id(),input,output,input).equals(ceiling),"all-cache-write usage equals the ceiling");
        }
        check(ReportBudget.estimate(0,0,0).signum()==0&&ReportBudget.ceiling(0,0).signum()==0,"no usage costs nothing");
        rejection(()->ReportBudget.estimate(100,10,101),"cache writes above input accepted");
        rejection(()->ReportBudget.estimate(-1,0,0),"negative input accepted");
        rejection(()->ReportBudget.estimate(0,-1,0),"negative output accepted");
        rejection(()->ReportBudget.estimate(10,0,-1),"negative cache writes accepted");
        rejection(()->ReportBudget.ceiling(-1,0),"negative ceiling input accepted");
        rejection(()->ReportBudget.ceiling("unknown-model",1,1),"unknown model ceiling accepted");
        // Rounds up to the next sen: one Luna input token costs a tiny fraction but is never billed as free.
        check(ReportBudget.estimate("gpt-6-luna",1,0,0).compareTo(new BigDecimal("0.01"))==0,"fractional cost rounds up, not down");
    }
}
