import app.routia.*;

public final class ReportApiErrorTest {
    static int checks;
    static void check(boolean value,String label){checks++;if(!value)throw new AssertionError(label);}
    public static void main(String[] args){
        for(int status:new int[]{400,401,403,404,413,415,422,429})
            check(ReportApiError.rejectedBeforeGeneration(status),status+" is rejected before generation");
        for(int status:new int[]{200,201,204,301,302,402,408,409,425,499,500,502,503,504,520,0,-1})
            check(!ReportApiError.rejectedBeforeGeneration(status),status+" stays uncertain");
        ReportApiError error=new ReportApiError(429);
        check(error.status==429&&error.rejectedBeforeGeneration(),"instance keeps status");
        check(error.getMessage().contains("429")&&error instanceof java.io.IOException,"message keeps status and remains an IOException");
        System.out.println("PASS "+checks+" report API error assertions");
    }
}
