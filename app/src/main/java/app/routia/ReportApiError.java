package app.routia;

import java.io.IOException;

/** A non-2xx HTTP response from the report provider. Never carries the response body or credentials. */
public final class ReportApiError extends IOException {
    public final int status;
    public ReportApiError(int status){super(Msg.f("report_api_error_check","API接続を確認してください (%1$d)",status));this.status=status;}
    /**
     * True only for statuses where the provider rejected the request before any generation, so no fee is charged:
     * malformed/unsupported requests, authentication/permission/region, unknown model or path, oversized payloads,
     * and rate or quota limits. Server errors, timeouts and anything unlisted stay uncertain and are never retried.
     */
    public static boolean rejectedBeforeGeneration(int status){
        return switch(status){
            case 400,401,403,404,413,415,422,429 -> true;
            default -> false;
        };
    }
    public boolean rejectedBeforeGeneration(){return rejectedBeforeGeneration(status);}
}
