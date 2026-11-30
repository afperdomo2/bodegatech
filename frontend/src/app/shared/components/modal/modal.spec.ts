import { Component, viewChild } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import type { TemplateRef } from '@angular/core';
import { Modal } from './modal';
import { ModalService } from '../../services/modal.service';

@Component({
  standalone: true,
  imports: [Modal],
  template: `
    <ng-template #tpl>
      <p class="modal-content">Contenido del modal</p>
    </ng-template>
    <bt-modal />
  `,
})
class Host {
  tpl = viewChild.required<TemplateRef<unknown>>('tpl');
}

describe('Modal', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const service = TestBed.inject(ModalService);
    const element = fixture.nativeElement as HTMLElement;
    return { fixture, host: fixture.componentInstance, service, element };
  }

  it('no renderiza el diálogo mientras el servicio está cerrado', () => {
    const { element } = setup();
    expect(element.querySelector('[role="dialog"]')).toBeNull();
  });

  it('renderiza título, aria-label, contenido y tamaño configurados', () => {
    const { fixture, host, service, element } = setup();
    service.open({ title: 'Editar producto', template: host.tpl(), size: 'xl' });
    fixture.detectChanges();

    const dialog = element.querySelector('[role="dialog"]') as HTMLElement;
    expect(dialog).toBeTruthy();
    expect(dialog.getAttribute('aria-modal')).toBe('true');
    expect(dialog.getAttribute('aria-label')).toBe('Editar producto');
    expect(dialog.classList.contains('max-w-[36rem]')).toBe(true);
    expect(element.querySelector('h2')?.textContent?.trim()).toBe('Editar producto');
    expect(element.textContent).toContain('Contenido del modal');
  });

  it('oculta el footer cuando hideFooter es true', () => {
    const { fixture, host, service, element } = setup();
    service.open({ title: 'Solo contenido', template: host.tpl(), hideFooter: true });
    fixture.detectChanges();

    expect(element.textContent).not.toContain('Cancelar');
    expect(element.textContent).not.toContain('Confirmar');
  });

  it('delega la confirmación en el servicio y cierra el diálogo', () => {
    const { fixture, host, service, element } = setup();
    const onConfirm = vi.fn();
    service.open({ title: 'Guardar', template: host.tpl(), onConfirm });
    fixture.detectChanges();

    const confirm = Array.from(element.querySelectorAll('button')).find((button) =>
      button.textContent?.includes('Confirmar'),
    ) as HTMLButtonElement;
    confirm.click();
    fixture.detectChanges();

    expect(onConfirm).toHaveBeenCalledTimes(1);
    expect(element.querySelector('[role="dialog"]')).toBeNull();
  });

  it('delega la cancelación en el servicio y cierra el diálogo', () => {
    const { fixture, host, service, element } = setup();
    const onCancel = vi.fn();
    service.open({ title: 'Descartar', template: host.tpl(), onCancel });
    fixture.detectChanges();

    const cancel = Array.from(element.querySelectorAll('button')).find((button) =>
      button.textContent?.includes('Cancelar'),
    ) as HTMLButtonElement;
    cancel.click();
    fixture.detectChanges();

    expect(onCancel).toHaveBeenCalledTimes(1);
    expect(element.querySelector('[role="dialog"]')).toBeNull();
  });

  it('cancela al hacer clic en el backdrop', () => {
    const { fixture, host, service, element } = setup();
    const onCancel = vi.fn();
    service.open({ title: 'Backdrop', template: host.tpl(), onCancel });
    fixture.detectChanges();

    const dialog = element.querySelector('[role="dialog"]') as HTMLElement;
    dialog.parentElement?.click();
    fixture.detectChanges();

    expect(onCancel).toHaveBeenCalledTimes(1);
    expect(element.querySelector('[role="dialog"]')).toBeNull();
  });
});
