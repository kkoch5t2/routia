package app.routia;
/** Numeric form values with field-specific messages; blanks are allowed only when optional. */
public final class Inputs {
    public static String clean(String raw){if(raw==null)return "";int start=0,end=raw.length();while(start<end&&(Character.isWhitespace(raw.charAt(start))||Character.isSpaceChar(raw.charAt(start))))start++;while(end>start&&(Character.isWhitespace(raw.charAt(end-1))||Character.isSpaceChar(raw.charAt(end-1))))end--;return raw.substring(start,end);}
    public static Double number(String raw,String label,double minimum,double maximum,boolean integer,boolean optional){
        if(clean(raw).isEmpty()){if(optional)return null;throw new IllegalArgumentException(Msg.f("inputs_required","%1$sを入力してください",label));}
        final double value;try{value=Double.parseDouble(clean(raw));}catch(NumberFormatException e){throw new IllegalArgumentException(Msg.f("inputs_not_number","%1$sは数値で入力してください",label));}
        if(!Double.isFinite(value)||value<minimum||value>maximum||integer&&value!=Math.rint(value))throw new IllegalArgumentException(integer?Msg.f("inputs_range_int","%1$sは%2$s〜%3$sの整数で入力してください",label,format(minimum),format(maximum)):Msg.f("inputs_range_number","%1$sは%2$s〜%3$sの数値で入力してください",label,format(minimum),format(maximum)));
        return value;
    }
    static String format(double n){return String.format(java.util.Locale.ROOT,"%.0f",n);}
    private Inputs(){}
}
