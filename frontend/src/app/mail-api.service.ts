import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiError, BatchResult, MailInfo, RecruiterInput } from './models';

@Injectable({ providedIn: 'root' })
export class MailApi {
  private readonly http = inject(HttpClient);

  info(): Observable<MailInfo> {
    return this.http.get<MailInfo>('/api/mails/info');
  }

  send(recruiters: RecruiterInput[], dryRun: boolean): Observable<BatchResult> {
    return this.http.post<BatchResult>('/api/mails/send', { recruiters, dryRun });
  }
}

/** Normalises any HTTP failure (including an unreachable server) into an {@link ApiError}. */
export function toApiError(err: unknown): ApiError {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) {
      return {
        status: 0,
        error: 'Network error',
        message: 'Cannot reach the server. Start the backend with:  java -jar target\\job-mail-sender.jar --web',
        fieldErrors: [],
      };
    }
    const body = err.error as Partial<ApiError> | null;
    if (body && typeof body === 'object' && typeof body.message === 'string') {
      return {
        status: err.status,
        error: body.error ?? err.statusText,
        message: body.message,
        fieldErrors: body.fieldErrors ?? [],
      };
    }
    if (err.status === 504 || err.status === 502) {
      return {
        status: err.status,
        error: 'Gateway error',
        message: 'The backend did not respond. Make sure it is running in --web mode on port 8080.',
        fieldErrors: [],
      };
    }
    return {
      status: err.status,
      error: err.statusText,
      message: `Request failed (HTTP ${err.status})`,
      fieldErrors: [],
    };
  }
  return { status: -1, error: 'Error', message: 'Something went wrong', fieldErrors: [] };
}
