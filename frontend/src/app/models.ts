export interface RecruiterInput {
  name: string;
  company: string;
  email: string;
}

export type ResultStatus = 'SENT' | 'FAILED' | 'SKIPPED' | 'PREVIEW' | 'NOT_ATTEMPTED';

export interface RecipientResult {
  email: string;
  status: ResultStatus;
  message: string;
}

export interface BatchResult {
  dryRun: boolean;
  total: number;
  sent: number;
  failed: number;
  skipped: number;
  previewed: number;
  aborted: boolean;
  results: RecipientResult[];
}

export interface MailInfo {
  from: string;
  subject: string;
  resumeFile: string;
  resumeFound: boolean;
  maxRecipients: number;
}

export interface FieldIssue {
  index: number;
  field: string;
  message: string;
}

export interface ApiError {
  status: number;
  error: string;
  message: string;
  fieldErrors: FieldIssue[];
}
