package app.routia;

import java.math.*;
import java.time.LocalDate;
import java.util.*;

/** Prices are Standard, short context. No tools or automatic retries. */
public final class ReportBudget {
    public static final int LIMIT_YEN=300, MIN_YEN=100, MAX_YEN=1000, STEP_YEN=50, INPUT_LIMIT=16000, DESIRED_OUTPUT=20000;
    /** Monthly cap on paid submissions per local calendar month, counted when a request is sent. */
    public static final int MONTHLY_LIMIT_YEN=1500, MONTHLY_MIN_YEN=500, MONTHLY_MAX_YEN=10000, MONTHLY_STEP_YEN=500;
    public static final String MODEL="gpt-6.1-sol", PRICE_CHECKED="2026-11-30";
    /** Paid generation stops after this many days; the notice starts PRICE_WARN_DAYS before. */
    public static final int PRICE_VALID_DAYS=30, PRICE_WARN_DAYS=7;
    public static final BigDecimal YEN_PER_USD=new BigDecimal("200"), MARGIN=new BigDecimal("1.30");
    private static final BigDecimal MILLION=new BigDecimal("1000000");
    public record Model(String id,String label,ReportDetail.T detailText,BigDecimal input,BigDecimal write,BigDecimal output) {
        public String detail(){return detailText.get();}
    }
    public static final List<Model> MODELS=Collections.unmodifiableList(Arrays.asList(
        new Model("gpt-6-luna","GPT-6 Luna",new ReportDetail.T("report_budget_001","低価格 · 出費を小さく"),new BigDecimal("0.1"),new BigDecimal("0.25"),new BigDecimal("0.5")),
        new Model(MODEL,"GPT-6.1 Sol",new ReportDetail.T("report_budget_002","バランス · 初期設定"),new BigDecimal("2"),new BigDecimal("5"),new BigDecimal("10")),
        new Model("gpt-6-astra","GPT-6 Astra",new ReportDetail.T("report_budget_003","高価格 · 同じ利用量でも出費が大きい"),new BigDecimal("10"),new BigDecimal("25"),new BigDecimal("50"))));
    public record Options(String model,int limitYen,ReportDetail detail,int monthlyYen) {
        public Options(String model,int limitYen){this(model,limitYen,ReportDetail.STANDARD);}
        public Options(String model,int limitYen,ReportDetail detail){this(model,limitYen,detail,MONTHLY_LIMIT_YEN);}
        public Options {
            Objects.requireNonNull(detail); ReportBudget.model(model);
            if(limitYen<MIN_YEN||limitYen>MAX_YEN||(limitYen-MIN_YEN)%STEP_YEN!=0)throw new IllegalArgumentException(Msg.t("report_budget_004","上限は100〜1,000円、50円刻みで選んでください"));
            if(monthlyYen<MONTHLY_MIN_YEN||monthlyYen>MONTHLY_MAX_YEN||(monthlyYen-MONTHLY_MIN_YEN)%MONTHLY_STEP_YEN!=0)throw new IllegalArgumentException(Msg.t("report_budget_005","月の上限は500〜10,000円、500円刻みで選んでください"));
        }
        /** A monthly cap below one report's cap could block every paid report, so saving rejects it. */
        public void requireConsistent(){if(monthlyYen<limitYen)throw new IllegalArgumentException(Msg.t("report_budget_006","月の上限は1回の上限以上にしてください"));}
    }
    /**
     * Amount a paid row counts against its month. Unsent rows count nothing. A completed report counts its
     * usage-based estimate; a sent but unconfirmed (stopped/sending) request counts its full reservation,
     * because the provider may have charged up to that amount.
     */
    public static BigDecimal committed(String state,double reserved,double estimated){
        if(reserved<=0)return BigDecimal.ZERO;
        BigDecimal r=BigDecimal.valueOf(reserved),e=BigDecimal.valueOf(Math.max(0,estimated));
        return "complete".equals(state)?e:r.max(e);
    }
    public static BigDecimal monthlyRemaining(int monthlyYen,BigDecimal used){return new BigDecimal(monthlyYen).subtract(used).max(BigDecimal.ZERO);}
    /** Stops before paid submission when this month's committed amount plus the new reservation exceeds the cap. */
    public static void checkMonthly(int monthlyYen,BigDecimal used,BigDecimal reservation){
        if(used.add(reservation).compareTo(new BigDecimal(monthlyYen))>0)throw monthlyStop(monthlyYen,used);
    }
    /** Cheap pre-check before any provider call: nothing is left this month. */
    public static void requireMonthlyRoom(int monthlyYen,BigDecimal used){
        if(used.compareTo(new BigDecimal(monthlyYen))>=0)throw monthlyStop(monthlyYen,used);
    }
    private static IllegalArgumentException monthlyStop(int monthlyYen,BigDecimal used){
        return new IllegalArgumentException(Msg.f("report_budget_month_cap_exceeded","今月の上限（%1$s円相当）を超えるため、有料生成前に停止しました。今月の使用見込み：%2$s円相当。来月1日以降に再実行するか、共通設定で月の上限を見直してください。",String.format(Locale.ROOT,"%,d",monthlyYen),String.format(Locale.ROOT,"%,d",used.setScale(0,RoundingMode.CEILING).intValue())));
    }
    /**
     * The provider may answer with a dated snapshot of the requested model (for example "gpt-6-luna-2026-11-01").
     * Only that exact form counts as the same model; any other name still stops the report.
     */
    public static boolean sameModel(String requested,String returned){
        if(requested==null||returned==null||requested.isEmpty())return false;
        if(returned.equals(requested))return true;
        return returned.startsWith(requested+"-")&&returned.substring(requested.length()+1).matches("\\d{4}-\\d{2}-\\d{2}");
    }
    public static Model model(String id) {for(Model m:MODELS)if(m.id().equals(id))return m;throw new IllegalArgumentException(Msg.t("report_budget_007","モデルの設定を確認してください"));}
    public static Options defaults(){return new Options(MODEL,LIMIT_YEN);}
    public static LocalDate priceExpires(){return LocalDate.parse(PRICE_CHECKED).plusDays(PRICE_VALID_DAYS);}
    public static boolean priceValid(LocalDate now){return !now.isBefore(LocalDate.parse(PRICE_CHECKED))&&!now.isAfter(priceExpires());}
    /** Days until paid generation stops (0 = last usable day, negative = already stopped). */
    public static long priceDaysLeft(LocalDate now){return java.time.temporal.ChronoUnit.DAYS.between(now,priceExpires());}
    /** Advance notice for the price-check deadline, or null while it is not yet near. */
    public static String priceNotice(LocalDate now){
        String date=priceExpires().getMonthValue()+"/"+priceExpires().getDayOfMonth();
        if(!priceValid(now))return Msg.f("report_budget_price_expired","⚠️ 料金情報の確認期限（%1$s）を過ぎたため、有料生成を停止しています。アプリの更新が必要です。",date);
        long left=priceDaysLeft(now);
        if(left>PRICE_WARN_DAYS)return null;
        return Msg.f("report_budget_price_warning","⚠️ 料金情報の確認期限は%1$sです（%2$s）。期限を過ぎると、アプリを更新するまで有料生成は停止します。",date,left==0?Msg.t("report_budget_008","今日まで"):left==1?Msg.f("report_budget_left_one","あと%1$d日",left):Msg.f("report_budget_left_other","あと%1$d日",left));
    }
    public record Reservation(int maxOutput, BigDecimal reservedYen) {}
    public static Reservation reserve(int inputTokens,LocalDate now){return reserve(defaults(),inputTokens,now);}
    public static Reservation reserve(Options options,int inputTokens,LocalDate now) {
        if(!priceValid(now))
            throw new IllegalArgumentException(Msg.t("report_budget_009","料金情報の更新が必要です。更新するまで有料生成は停止します"));
        if(inputTokens<1||inputTokens>INPUT_LIMIT)throw new IllegalArgumentException(Msg.t("report_budget_010","記録が多いため、送信する期間を短くしてください"));
        Model m=model(options.model());
        BigDecimal usd=new BigDecimal(options.limitYen()).divide(YEN_PER_USD.multiply(MARGIN),16,RoundingMode.DOWN);
        BigDecimal available=usd.subtract(m.write().multiply(new BigDecimal(inputTokens)).divide(MILLION));
        int output=Math.min(DESIRED_OUTPUT,available.multiply(MILLION).divide(m.output(),0,RoundingMode.DOWN).intValue());
        if(output<6000)throw new IllegalArgumentException(Msg.t("report_budget_011","このモデルと記録量では上限内で生成できません。モデルか上限を変更してください"));
        return new Reservation(output,ceiling(m.id(),inputTokens,output));
    }
    public static BigDecimal ceiling(int input,int output){return ceiling(MODEL,input,output);}
    public static BigDecimal ceiling(String id,int input,int output) {
        if(input<0||output<0)throw new IllegalArgumentException("Invalid usage");
        Model m=model(id);return yen(m.write().multiply(new BigDecimal(input)).add(m.output().multiply(new BigDecimal(output))));
    }
    public static BigDecimal estimate(int input,int output,int cacheWrite){return estimate(MODEL,input,output,cacheWrite);}
    public static BigDecimal estimate(String id,int input,int output,int cacheWrite) {
        if(input<0||output<0||cacheWrite<0||cacheWrite>input)throw new IllegalArgumentException("Invalid usage");
        Model m=model(id);return yen(new BigDecimal(input-cacheWrite).multiply(m.input()).add(new BigDecimal(output).multiply(m.output())).add(new BigDecimal(cacheWrite).multiply(m.write())));
    }
    private static BigDecimal yen(BigDecimal usd){return usd.divide(MILLION).multiply(YEN_PER_USD).multiply(MARGIN).setScale(2,RoundingMode.CEILING);}
    /** Planning assumptions, not observations or spending limits. Visible includes JSON. */
    public record UsageScenario(int inputMin,int inputMax,int reasoningMin,int reasoningMax,int visibleMin,int visibleMax) {}
    public static UsageScenario scenario(ReportDetail detail){
        Objects.requireNonNull(detail);
        return switch(detail){
            case BRIEF -> new UsageScenario(4000,10000,1000,5000,500,1000);
            case STANDARD -> new UsageScenario(4000,10000,1000,5000,1000,2000);
            case DETAILED -> new UsageScenario(4000,10000,1000,5000,2500,4500);
        };
    }
    public record CostRange(BigDecimal low,BigDecimal high){
        public String label(){
            int scale=high.compareTo(BigDecimal.TEN)<0?1:0;
            BigDecimal step=high.compareTo(new BigDecimal("100"))>=0?new BigDecimal("5"):scale==1?new BigDecimal("0.1"):BigDecimal.ONE;
            String lower=low.setScale(scale,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
            String upper=high.divide(step,0,RoundingMode.CEILING).multiply(step).stripTrailingZeros().toPlainString();
            return Msg.f("report_budget_cost_range","約%1$s〜%2$s円 / 回",lower,upper);
        }
    }
    public static CostRange referenceRange(String id,ReportDetail detail){
        Model m=model(id);UsageScenario s=scenario(detail);
        return new CostRange(
            yen(m.input().multiply(new BigDecimal(s.inputMin())).add(m.output().multiply(new BigDecimal(s.reasoningMin()+s.visibleMin())))),
            yen(m.input().multiply(new BigDecimal(s.inputMax())).add(m.output().multiply(new BigDecimal(s.reasoningMax()+s.visibleMax())))));
    }
    public static String referenceLabel(String id,ReportDetail detail){return referenceRange(id,detail).label();}
    /** Overall model comparison spans every report depth, independently of the current selection. */
    public static CostRange allDepthRange(String id){
        BigDecimal low=null,high=null;
        for(ReportDetail d:ReportDetail.values()){
            CostRange range=referenceRange(id,d);
            low=low==null?range.low():low.min(range.low());
            high=high==null?range.high():high.max(range.high());
        }
        return new CostRange(low,high);
    }
    public static String allDepthLabel(String id){return allDepthRange(id).label();}

    private ReportBudget(){}
}
