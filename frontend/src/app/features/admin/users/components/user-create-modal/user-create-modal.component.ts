import { Component, input, ViewChild } from '@angular/core';
import type { TemplateRef } from '@angular/core';
import { UserFormComponent } from '../user-form/user-form.component';

@Component({
  selector: 'bt-user-create-modal',
  standalone: true,
  imports: [UserFormComponent],
  template: `
    <ng-template #template>
      <bt-user-form #form mode="create" [fieldErrors]="fieldErrors()" />
    </ng-template>
  `,
})
export class UserCreateModalComponent {
  fieldErrors = input<Record<string, string>>({});

  @ViewChild('template') templateRef!: TemplateRef<unknown>;
  @ViewChild('form') form!: UserFormComponent;
}
