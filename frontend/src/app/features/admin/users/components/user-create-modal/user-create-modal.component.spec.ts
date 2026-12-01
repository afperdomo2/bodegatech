import { NgTemplateOutlet } from '@angular/common';
import { Component, ViewChild } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { UserCreateModalComponent } from './user-create-modal.component';
import { UserFormComponent } from '../user-form/user-form.component';

@Component({
  standalone: true,
  imports: [NgTemplateOutlet, UserCreateModalComponent],
  template: `
    <bt-user-create-modal #modal />
    <button type="button" (click)="show = true">open</button>
    @if (show && modal.templateRef) {
      <ng-container *ngTemplateOutlet="modal.templateRef" />
    }
  `,
})
class Host {
  @ViewChild(UserCreateModalComponent) modal!: UserCreateModalComponent;
  show = false;
}

describe('UserCreateModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  it('expone el template y el formulario interno', () => {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();

    const modal = fixture.componentInstance.modal;
    expect(modal.templateRef).toBeTruthy();

    (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(modal.form).toBeInstanceOf(UserFormComponent);
  });
});
