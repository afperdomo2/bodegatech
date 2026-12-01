import { Component, input, ViewChild } from '@angular/core';
import type { TemplateRef } from '@angular/core';
import { UserFormComponent } from '../user-form/user-form.component';
import type { UserDetail } from '../../../../../core/models/user.models';

@Component({
  selector: 'bt-user-edit-modal',
  standalone: true,
  imports: [UserFormComponent],
  template: `
    <ng-template #template>
      <bt-user-form
        #form
        mode="edit"
        [user]="user()"
        [loading]="loading()"
        [lockAccess]="lockAccess()"
        [fieldErrors]="fieldErrors()"
      />
    </ng-template>
  `,
})
export class UserEditModalComponent {
  user = input<UserDetail | null>(null);
  loading = input(false);
  lockAccess = input(false);
  fieldErrors = input<Record<string, string>>({});

  @ViewChild('template') templateRef!: TemplateRef<unknown>;
  @ViewChild('form') form!: UserFormComponent;
}
