import { TestBed } from '@angular/core/testing';
import { TemplateRef } from '@angular/core';
import { ModalService } from './modal.service';
import type { ModalConfig } from './modal.service';

/**
 * `TemplateRef` es abstracto: se crea un objeto con su prototipo para que
 * `instanceof TemplateRef` sea verdadero sin necesitar un componente host.
 */
function createTemplateRef(): TemplateRef<unknown> {
  return Object.create(TemplateRef.prototype) as TemplateRef<unknown>;
}

describe('ModalService', () => {
  let service: ModalService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [ModalService] });
    service = TestBed.inject(ModalService);
  });

  it('open con TemplateRef usa tamaño lg y resetea opciones previas', () => {
    const firstTemplate = createTemplateRef();
    service.open({
      title: 'Editar producto',
      template: firstTemplate,
      size: 'xl',
      hideFooter: true,
    });

    const directTemplate = createTemplateRef();
    service.open(directTemplate);

    expect(service.isOpen()).toBe(true);
    expect(service.template()).toBe(directTemplate);
    expect(service.title()).toBe('');
    expect(service.size()).toBe('lg');
    expect(service.hideFooter()).toBe(false);
  });

  it('open con config aplica título, template, tamaño y footer', () => {
    const template = createTemplateRef();
    const config: ModalConfig = {
      title: 'Crear categoría',
      template,
      size: '2xl',
      hideFooter: true,
    };

    service.open(config);

    expect(service.isOpen()).toBe(true);
    expect(service.title()).toBe('Crear categoría');
    expect(service.template()).toBe(template);
    expect(service.size()).toBe('2xl');
    expect(service.hideFooter()).toBe(true);
  });

  it('open con config sin tamaño ni hideFooter usa los valores por defecto', () => {
    const template = createTemplateRef();

    service.open({ template });

    expect(service.title()).toBe('');
    expect(service.size()).toBe('lg');
    expect(service.hideFooter()).toBe(false);
  });

  it('confirm ejecuta el callback y cierra el modal', () => {
    const onConfirm = vi.fn((): void => undefined);
    service.open({ template: createTemplateRef(), onConfirm });

    service.confirm();

    expect(onConfirm).toHaveBeenCalledTimes(1);
    expect(service.isOpen()).toBe(false);
    expect(service.template()).toBeNull();
  });

  it('confirm NO cierra si el callback devuelve false', () => {
    const onConfirm = vi.fn((): false => false);
    const template = createTemplateRef();
    service.open({ title: 'Validación', template, onConfirm });

    service.confirm();

    expect(onConfirm).toHaveBeenCalledTimes(1);
    expect(service.isOpen()).toBe(true);
    expect(service.template()).toBe(template);
    expect(service.title()).toBe('Validación');
  });

  it('cancel ejecuta el callback y cierra el modal', () => {
    const onCancel = vi.fn((): void => undefined);
    service.open({ template: createTemplateRef(), onCancel });

    service.cancel();

    expect(onCancel).toHaveBeenCalledTimes(1);
    expect(service.isOpen()).toBe(false);
    expect(service.template()).toBeNull();
  });

  it('close resetea estado y callbacks pendientes', () => {
    const onConfirm = vi.fn((): void => undefined);
    const onCancel = vi.fn((): void => undefined);
    const onLoading = vi.fn((): boolean => true);
    service.open({
      title: 'Confirmar',
      template: createTemplateRef(),
      size: 'sm',
      hideFooter: true,
      onConfirm,
      onCancel,
      isLoading: onLoading,
    });

    service.close();

    expect(service.isOpen()).toBe(false);
    expect(service.template()).toBeNull();
    expect(service.title()).toBe('');
    expect(service.hideFooter()).toBe(false);
    expect(service.isLoading()).toBe(false);

    service.confirm();
    service.cancel();

    expect(onConfirm).not.toHaveBeenCalled();
    expect(onCancel).not.toHaveBeenCalled();
  });

  it('isLoading delega en el callback y por defecto es false', () => {
    const template = createTemplateRef();
    service.open(template);
    expect(service.isLoading()).toBe(false);

    service.open({ template, isLoading: () => true });
    expect(service.isLoading()).toBe(true);
  });
});
