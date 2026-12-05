package app.routia;

/** Prose depth and matching limits; character ranges are guidance, never a quota. */
public enum ReportDetail {
    BRIEF("brief",new T("report_detail_001","簡潔"),new T("report_detail_002","要点と、優先する改善策を短く"),"250〜450",600,1,
        60,18,100,20,100,45,100,70,20,70,55,
        new T("report_detail_003","要点と最優先の改善策を各1件に絞る。理由と試したあとの確認は省略せず、短く具体的に書く。")),
    STANDARD("standard",new T("report_detail_004","標準"),new T("report_detail_005","傾向・改善策・根拠をひと通り"),"500〜800",1000,2,
        70,18,90,20,90,45,85,60,20,70,55,
        new T("report_detail_006","判断に役立つ傾向、本人に合う改善策、その理由と研究上の根拠をひと通り説明する。")),
    DETAILED("detailed",new T("report_detail_007","詳細"),new T("report_detail_008","提案の理由・試し方まで詳しく"),"1,400〜2,200",2800,2,
        100,24,320,28,280,100,300,220,28,220,120,
        new T("report_detail_009","記録の具体的な比較と複数の解釈を検討し、提案を選ぶ本人固有の理由、次回の手順、試行後の確かめ方、研究が支える範囲を掘り下げる。実記録が少なければ短くてよい。提案は優先度の高い1つを基本とし、必要な場合だけ2つ。"));

    public final String id;private final String range;private final T labelT,descriptionT;
    static final class T{final String key,ja,en;T(String key,String ja){this(key,ja,null);}T(String key,String ja,String en){this.key=key;this.ja=ja;this.en=en;}String get(){return Msg.t(key,ja);}String prompt(boolean english){return english&&en!=null?en:ja;}}
    public String label(){return labelT.get();}
    /** Guide length for the report text: characters in Japanese, words in English (see the report_detail_range_* strings). */
    public String range(){return Msg.t("report_detail_range_"+id,range);}
    public String description(){return descriptionT.get();}
    public final int total,cards,headline,insightTitle,insightDetail,actionTitle,why,cue,step,effect,lensName,lensDetail,limit;
    private final T guidance;
    ReportDetail(String id,T label,T description,String range,int total,int cards,
        int headline,int insightTitle,int insightDetail,int actionTitle,int why,int cue,int step,int effect,int lensName,int lensDetail,int limit,T guidance){
        this.id=id;this.labelT=label;this.descriptionT=description;this.range=range;this.total=total;this.cards=cards;
        this.headline=headline;this.insightTitle=insightTitle;this.insightDetail=insightDetail;this.actionTitle=actionTitle;
        this.why=why;this.cue=cue;this.step=step;this.effect=effect;this.lensName=lensName;this.lensDetail=lensDetail;this.limit=limit;this.guidance=guidance;
    }
    public static ReportDetail fromId(String id){
        for(ReportDetail d:values())if(d.id.equals(id))return d;
        throw new IllegalArgumentException(Msg.t("report_detail_010","レポートの詳しさを確認してください"));
    }
    public String instructions(){return instructions(false);}
    /** Depth instructions for the model, in the language of the report being requested. */
    public String instructions(boolean english){
        if(english){
            String words=id.equals("brief")?"80-150":id.equals("standard")?"170-270":"470-730";String name=id.equals("brief")?"Brief":id.equals("standard")?"Standard":"Detailed";
            return "\n[Report depth: "+name+"]\nThe body text totals about "+words+" words, at most "+total*3+" characters. "
                +guidance.prompt(true)+" Each array has 1-"+cards+" items. The length is a guide: do not pad without basis, repeat the same explanation, or inflate. Prioritize necessary content, and it is fine to fall short of the lower end of the guide.\n";
        }
        return "\n【レポートの詳しさ："+labelT.ja+"】\n日本語の本文合計は"+range+"字程度、最大"+total+"字。"
            +guidance.prompt(false)+" 各配列は1〜"+cards+"件。文字数は目安であり、根拠のない補完・同じ説明の繰り返し・水増しをしない。必要な内容を優先し、目安の下限に届かなくてもよい。\n";
    }
}
