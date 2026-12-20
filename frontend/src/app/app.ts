import { Component, OnInit, computed, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormArray,
  FormControl,
  FormGroup,
  FormsModule,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { ConfirmationService, MessageService } from 'primeng/api';
import { Button } from 'primeng/button';
import { Card } from 'primeng/card';
import { ConfirmDialog } from 'primeng/confirmdialog';
import { Dialog } from 'primeng/dialog';
import { InputText } from 'primeng/inputtext';
import { Message } from 'primeng/message';
import { TableModule } from 'primeng/table';
import { Tag } from 'primeng/tag';
import { Textarea } from 'primeng/textarea';
import { ToggleSwitch } from 'primeng/toggleswitch';
import { Toast } from 'primeng/toast';
import { Tooltip } from 'primeng/tooltip';
import { MailApi, toApiError } from './mail-api.service';
import { ApiError, BatchResult, MailInfo, RecruiterInput, ResultStatus } from './models';

// Same rule as the backend (EmailValidator.java)
const EMAIL_PATTERN = /^[A-Za-z0-9._%+'-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}$/;

type RowGroup = FormGroup<{
  name: FormControl<string>;
  company: FormControl<string>;
  email: FormControl<string>;
}>;

@Component({
  selector: 'app-root',
  imports: [
    FormsModule,
    ReactiveFormsModule,
    Button,
    Card,
    ConfirmDialog,
    Dialog,
    InputText,
    Message,
    TableModule,
    Tag,
    Textarea,
    ToggleSwitch,
    Toast,
    Tooltip,
  ],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App implements OnInit {
  private readonly api = inject(MailApi);
  private readonly messages = inject(MessageService);
  private readonly confirmation = inject(ConfirmationService);

  protected readonly rows = new FormArray<RowGroup>([]);
  protected readonly dryRun = new FormControl(false, { nonNullable: true });

  protected readonly info = signal<MailInfo | null>(null);
  protected readonly infoError = signal<string | null>(null);
  protected readonly sending = signal(false);
  protected readonly result = signal<BatchResult | null>(null);
  protected readonly errorBanner = signal<string | null>(null);
  protected readonly rowCount = signal(0);

  protected readonly bulkVisible = signal(false);
  protected bulkText = '';
  protected readonly bulkNote = signal<string | null>(null);

  protected readonly maxRecipients = computed(() => this.info()?.maxRecipients ?? 100);

  ngOnInit(): void {
    this.addRow();
    this.loadInfo();
  }

  protected loadInfo(): void {
    this.api.info().subscribe({
      next: (info) => {
        this.info.set(info);
        this.infoError.set(null);
      },
      error: (err) => this.infoError.set(toApiError(err).message),
    });
  }

  protected addRow(value?: Partial<RecruiterInput>): void {
    const email = new FormControl(value?.email ?? '', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(254), Validators.pattern(EMAIL_PATTERN), this.duplicateEmail],
    });
    const row: RowGroup = new FormGroup({
      name: new FormControl(value?.name ?? '', { nonNullable: true, validators: [Validators.maxLength(100)] }),
      company: new FormControl(value?.company ?? '', { nonNullable: true, validators: [Validators.maxLength(100)] }),
      email,
    });
    this.rows.push(row);
    this.afterRowsChanged();
  }

  protected removeRow(index: number): void {
    this.rows.removeAt(index);
    if (this.rows.length === 0) {
      this.addRow();
    }
    this.afterRowsChanged();
  }

  protected clearAll(): void {
    this.rows.clear();
    this.result.set(null);
    this.errorBanner.set(null);
    this.addRow();
  }

  protected removeSent(): void {
    const sent = new Set(
      (this.result()?.results ?? []).filter((r) => r.status === 'SENT' || r.status === 'SKIPPED').map((r) => r.email),
    );
    for (let i = this.rows.length - 1; i >= 0; i--) {
      if (sent.has(this.rows.at(i).controls.email.value.trim().toLowerCase())) {
        this.rows.removeAt(i);
      }
    }
    if (this.rows.length === 0) {
      this.addRow();
    }
    this.afterRowsChanged();
  }

  protected openBulk(): void {
    this.bulkText = '';
    this.bulkNote.set(null);
    this.bulkVisible.set(true);
  }

  /** Accepts lines such as "Name, Company, email@x.com" (or just an email); lines without an email are ignored. */
  protected importBulk(): void {
    let added = 0;
    let ignored = 0;
    const lines = this.bulkText.split(/\r?\n/).map((l) => l.trim()).filter((l) => l.length > 0);
    const parsed: RecruiterInput[] = [];
    for (const line of lines) {
      const parts = line.split(/[,;\t]/).map((p) => p.trim()).filter((p) => p.length > 0);
      const email = parts.find((p) => p.includes('@'));
      if (!email) {
        ignored++;
        continue;
      }
      const rest = parts.filter((p) => p !== email);
      parsed.push({ name: rest[0] ?? '', company: rest[1] ?? '', email });
      added++;
    }
    if (added === 0) {
      this.bulkNote.set('No valid lines found. Use one recruiter per line: Name, Company, email');
      return;
    }
    if (this.rows.length === 1 && this.isBlank(this.rows.at(0))) {
      this.rows.clear();
    }
    parsed.forEach((p) => this.addRow(p));
    this.bulkVisible.set(false);
    this.messages.add({
      severity: 'success',
      summary: 'Imported',
      detail: `${added} recruiter(s) added${ignored ? `, ${ignored} line(s) ignored (no email)` : ''}`,
    });
  }

  protected send(): void {
    this.errorBanner.set(null);
    this.rows.controls.forEach((r) => r.markAllAsTouched());

    const filled = this.rows.controls.filter((r) => !this.isBlank(r));
    if (filled.length === 0) {
      this.errorBanner.set('Add at least one recruiter before sending.');
      return;
    }
    if (filled.length > this.maxRecipients()) {
      this.errorBanner.set(`You can send to at most ${this.maxRecipients()} recruiters at a time.`);
      return;
    }
    // Drop untouched blank rows so they do not block the form
    for (let i = this.rows.length - 1; i >= 0; i--) {
      if (this.isBlank(this.rows.at(i))) {
        this.rows.removeAt(i);
      }
    }
    this.afterRowsChanged();
    this.rows.controls.forEach((r) => r.markAllAsTouched());

    if (this.rows.invalid) {
      this.errorBanner.set('Please fix the highlighted fields.');
      return;
    }

    const payload: RecruiterInput[] = this.rows.controls.map((r) => r.getRawValue());
    if (this.dryRun.value) {
      this.submit(payload, true);
      return;
    }
    this.confirmation.confirm({
      header: 'Send emails',
      message: `Send the application email with your resume to ${payload.length} recruiter(s)?`,
      icon: 'pi pi-send',
      acceptLabel: 'Send',
      rejectLabel: 'Cancel',
      accept: () => this.submit(payload, false),
    });
  }

  private submit(payload: RecruiterInput[], dryRun: boolean): void {
    this.sending.set(true);
    this.result.set(null);
    this.api.send(payload, dryRun).subscribe({
      next: (res) => {
        this.sending.set(false);
        this.result.set(res);
        this.showOutcomeToast(res);
      },
      error: (err) => {
        this.sending.set(false);
        this.handleError(toApiError(err));
      },
    });
  }

  private showOutcomeToast(res: BatchResult): void {
    if (res.aborted) {
      this.messages.add({ severity: 'error', summary: 'Run aborted', detail: 'Check the results below.', life: 8000 });
    } else if (res.dryRun) {
      this.messages.add({ severity: 'info', summary: 'Dry run', detail: `${res.previewed} email(s) previewed, nothing sent` });
    } else if (res.failed > 0) {
      this.messages.add({
        severity: 'warn',
        summary: 'Finished with failures',
        detail: `${res.sent} sent, ${res.failed} failed`,
        life: 8000,
      });
    } else {
      this.messages.add({ severity: 'success', summary: 'Done', detail: `${res.sent} sent, ${res.skipped} skipped` });
    }
  }

  private handleError(error: ApiError): void {
    this.errorBanner.set(error.message);
    for (const issue of error.fieldErrors) {
      const control = this.rows.at(issue.index)?.get(issue.field);
      if (control) {
        control.setErrors({ server: issue.message });
        control.markAsTouched();
      }
    }
    this.messages.add({
      severity: 'error',
      summary: error.status === 409 ? 'Busy' : 'Request failed',
      detail: error.message,
      life: 8000,
    });
  }

  protected errorOf(row: RowGroup, field: 'name' | 'company' | 'email'): string | null {
    const control = row.controls[field];
    if (!(control.touched || control.dirty) || !control.errors) {
      return null;
    }
    const errors = control.errors;
    if (errors['server']) return String(errors['server']);
    if (errors['required']) return 'Email is required';
    if (errors['duplicate']) return 'Duplicate email in the list';
    if (errors['pattern']) return 'Enter a valid email address';
    if (errors['maxlength']) return `Too long (max ${errors['maxlength'].requiredLength})`;
    return 'Invalid value';
  }

  protected severity(status: ResultStatus): 'success' | 'danger' | 'warn' | 'info' | 'secondary' {
    switch (status) {
      case 'SENT':
        return 'success';
      case 'FAILED':
        return 'danger';
      case 'SKIPPED':
        return 'warn';
      case 'PREVIEW':
        return 'info';
      default:
        return 'secondary';
    }
  }

  protected label(status: ResultStatus): string {
    return status === 'NOT_ATTEMPTED' ? 'NOT TRIED' : status;
  }

  protected revalidate(): void {
    this.afterRowsChanged();
  }

  private afterRowsChanged(): void {
    this.rowCount.set(this.rows.length);
    this.rows.controls.forEach((r) => r.controls.email.updateValueAndValidity({ emitEvent: false }));
  }

  private isBlank(row: RowGroup): boolean {
    const v = row.getRawValue();
    return !v.name.trim() && !v.company.trim() && !v.email.trim();
  }

  /** Flags an email that already appears in an earlier row. */
  private readonly duplicateEmail = (control: AbstractControl): ValidationErrors | null => {
    const value = String(control.value ?? '').trim().toLowerCase();
    const rows = control.parent?.parent as FormArray<RowGroup> | null;
    if (!value || !rows?.controls) {
      return null;
    }
    for (const row of rows.controls) {
      if (row.controls.email === control) {
        return null;
      }
      if (row.controls.email.value.trim().toLowerCase() === value) {
        return { duplicate: true };
      }
    }
    return null;
  };
}
