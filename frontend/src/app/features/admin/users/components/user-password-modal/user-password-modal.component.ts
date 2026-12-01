import { Component, input, ViewChild } from '@angular/core';
import type { TemplateRef } from '@angular/core';
import { UserPasswordFormComponent } from '../user-password-form/user-password-form.component';

@Component({
  selector: 'bt-user-password-modal',
  standalone: true,
  imports: [UserPasswordFormComponent],
  template: `
    <ng-template #template>
      <bt-user-password-form #form [fieldErrors]="fieldErrors()" />
    </ng-template>
  `,
})
export class UserPasswordModalComponent {
  fieldErrors = input<Record<string, string>>({});

  @ViewChild('template') templateRef!: TemplateRef<unknown>;
  @ViewChild('form') form!: UserPasswordFormComponent;
}
