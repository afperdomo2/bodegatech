import { Component, ViewChild, ViewContainerRef } from '@angular/core';
import type { AfterViewInit } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import type { ComponentFixture } from '@angular/core/testing';
import { HttpErrorResponse, HttpEventType } from '@angular/common/http';
import { Subject, of, throwError } from 'rxjs';
import { ProductImageService } from '../../../../core/services/product-image.service';
import { ToastService } from '../../../../shared/services/toast.service';
import type { ApiResponse } from '../../../../core/models/api.models';
import type { ProductImageDto } from '../../../../core/models/responses/product.responses';
import { ok, productImage } from '../../../../../testing/fixtures';
import { stubCreateObjectUrl } from '../../../../../testing/dom-stubs';
import { ProductImagesModalComponent } from './product-images-modal.component';

const imageServiceMock = {
  getProductImages: vi.fn(),
  generatePresignedUrls: vi.fn(),
  uploadToS3: vi.fn(),
  confirmImages: vi.fn(),
  setMainImage: vi.fn(),
  deleteImage: vi.fn(),
};

const toastMock = {
  success: vi.fn(),
  error: vi.fn(),
  warning: vi.fn(),
  info: vi.fn(),
};

@Component({
  standalone: true,
  imports: [ProductImagesModalComponent],
  template: `
    <bt-product-images-modal productId="prod-1" productName="Laptop Lenovo" #modal />
    <ng-container #anchor />
  `,
})
class HostComponent implements AfterViewInit {
  @ViewChild('modal', { static: true }) modal!: ProductImagesModalComponent;
  @ViewChild('anchor', { static: true, read: ViewContainerRef }) anchor!: ViewContainerRef;

  ngAfterViewInit(): void {
    this.anchor.createEmbeddedView(this.modal.imagesModalTemplate);
  }
}

describe('ProductImagesModalComponent', () => {
  beforeEach(async () => {
    vi.resetAllMocks();
    stubCreateObjectUrl();
    await TestBed.configureTestingModule({
      imports: [HostComponent],
      providers: [
        { provide: ProductImageService, useValue: imageServiceMock },
        { provide: ToastService, useValue: toastMock },
      ],
    }).compileComponents();
  });

  function setup(): {
    fixture: ComponentFixture<HostComponent>;
    modal: ProductImagesModalComponent;
    host: HTMLElement;
  } {
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    fixture.detectChanges();

    return {
      fixture,
      modal: fixture.componentInstance.modal,
      host: fixture.nativeElement as HTMLElement,
    };
  }

  function loadImages(images: ProductImageDto[]): void {
    imageServiceMock.getProductImages.mockReturnValue(
      of(ok(images) as ApiResponse<ProductImageDto[]>),
    );
  }

  function selectFile(host: HTMLElement, file: File): void {
    const input = host.querySelector<HTMLInputElement>('input[type="file"]');
    if (!input) throw new Error('No se encontró el input de archivos');
    Object.defineProperty(input, 'files', { value: [file], configurable: true });
    input.dispatchEvent(new Event('change'));
  }

  it('carga las imágenes existentes y marca cuál es la principal', () => {
    const { fixture, modal, host } = setup();
    loadImages([
      productImage(),
      productImage({
        id: 'img-2',
        thumbnailUrl: 'https://cdn.example.com/thumb-2.jpg',
        isMain: false,
      }),
    ]);

    modal.loadExistingImages();
    fixture.detectChanges();

    expect(imageServiceMock.getProductImages).toHaveBeenCalledWith('prod-1');
    expect(host.querySelectorAll('img').length).toBe(2);
    expect(host.textContent).toContain('2 imagen(es)');
    expect(host.textContent).toContain('★');
    expect(modal.mainImageUrl()).toBe('https://cdn.example.com/products/product-1-thumb.jpg');
  });

  it('mantiene el indicador de carga hasta que responde el backend', () => {
    const { fixture, modal, host } = setup();
    const response$ = new Subject<ApiResponse<ProductImageDto[]>>();
    imageServiceMock.getProductImages.mockReturnValue(response$.asObservable());

    modal.loadExistingImages();
    fixture.detectChanges();
    expect(host.textContent).toContain('Cargando imágenes guardadas...');

    response$.next(ok([productImage()]));
    response$.complete();
    fixture.detectChanges();

    expect(host.textContent).not.toContain('Cargando imágenes guardadas...');
    expect(modal.isLoadingExistingImages()).toBe(false);
  });

  it('notifica un error al cargar las imágenes existentes', () => {
    const { fixture, modal } = setup();
    imageServiceMock.getProductImages.mockReturnValue(throwError(() => new Error('fallo')));

    modal.loadExistingImages();
    fixture.detectChanges();

    expect(toastMock.error).toHaveBeenCalledWith('Error al cargar imágenes');
    expect(modal.isLoadingExistingImages()).toBe(false);
  });

  it('marca una imagen existente como principal', () => {
    const { fixture, modal, host } = setup();
    loadImages([
      productImage(),
      productImage({
        id: 'img-2',
        thumbnailUrl: 'https://cdn.example.com/thumb-2.jpg',
        isMain: false,
      }),
    ]);
    imageServiceMock.setMainImage.mockReturnValue(of(undefined));
    modal.loadExistingImages();
    fixture.detectChanges();

    host.querySelector<HTMLButtonElement>('button[title="Marcar como principal"]')?.click();
    fixture.detectChanges();

    expect(imageServiceMock.setMainImage).toHaveBeenCalledWith('prod-1', 'img-2');
    expect(toastMock.success).toHaveBeenCalledWith('Imagen principal actualizada');
    expect(modal.uploadItems().find((item) => item.imageId === 'img-2')?.isMain).toBe(true);
  });

  it('pide confirmación y elimina una imagen existente en el backend', () => {
    const { fixture, modal, host } = setup();
    loadImages([
      productImage(),
      productImage({
        id: 'img-2',
        thumbnailUrl: 'https://cdn.example.com/thumb-2.jpg',
        isMain: false,
      }),
    ]);
    imageServiceMock.deleteImage.mockReturnValue(of(undefined));
    modal.loadExistingImages();
    fixture.detectChanges();

    host.querySelector<HTMLButtonElement>('button[title="Eliminar imagen"]')?.click();
    fixture.detectChanges();
    expect(host.textContent).toContain('¿Eliminar esta imagen?');

    host.querySelector<HTMLButtonElement>('button[title="Confirmar eliminación"]')?.click();
    fixture.detectChanges();

    expect(imageServiceMock.deleteImage).toHaveBeenCalledWith('prod-1', 'img-1');
    expect(toastMock.success).toHaveBeenCalledWith('Imagen eliminada');
    expect(modal.uploadItems()).toHaveLength(1);
  });

  it('permite cancelar la eliminación sin llamar al backend', () => {
    const { fixture, modal, host } = setup();
    loadImages([productImage()]);
    modal.loadExistingImages();
    fixture.detectChanges();

    host.querySelector<HTMLButtonElement>('button[title="Eliminar imagen"]')?.click();
    fixture.detectChanges();
    host.querySelector<HTMLButtonElement>('button[title="Cancelar"]')?.click();
    fixture.detectChanges();

    expect(host.textContent).not.toContain('¿Eliminar esta imagen?');
    expect(imageServiceMock.deleteImage).not.toHaveBeenCalled();
  });

  it('rechaza archivos que no son JPG, PNG o WEBP', () => {
    const { fixture, host } = setup();

    selectFile(host, new File(['x'], 'notas.txt', { type: 'text/plain' }));
    fixture.detectChanges();

    expect(toastMock.error).toHaveBeenCalledWith(
      'notas.txt no es una imagen válida (JPG, PNG, WEBP)',
    );
    expect(imageServiceMock.generatePresignedUrls).not.toHaveBeenCalled();
    expect(host.querySelector('.grid img')).toBeNull();
  });

  it('rechaza archivos que superan los 5 MB', () => {
    const { fixture, host } = setup();
    const file = new File(['x'], 'grande.png', { type: 'image/png' });
    Object.defineProperty(file, 'size', { value: 6 * 1024 * 1024 });

    selectFile(host, file);
    fixture.detectChanges();

    expect(toastMock.error).toHaveBeenCalledWith('grande.png excede el tamaño máximo de 5 MB');
    expect(imageServiceMock.generatePresignedUrls).not.toHaveBeenCalled();
  });

  it('genera la vista previa local y solicita la URL pre-firmada', () => {
    const { fixture, modal, host } = setup();
    const pending$ = new Subject<never>();
    imageServiceMock.generatePresignedUrls.mockReturnValue(pending$.asObservable());
    const file = new File(['x'], 'foto.png', { type: 'image/png' });

    selectFile(host, file);
    fixture.detectChanges();

    expect(imageServiceMock.generatePresignedUrls).toHaveBeenCalledWith('prod-1', ['foto.png']);
    expect(modal.uploadItems()).toHaveLength(1);
    expect(modal.uploadItems()[0].previewUrl).toBe('blob:preview');
    expect(host.querySelector<HTMLImageElement>('img')?.getAttribute('src')).toBe('blob:preview');
  });

  it('completa presigned, subida a S3 y confirmación en el backend', () => {
    const { fixture, modal, host } = setup();
    imageServiceMock.generatePresignedUrls.mockReturnValue(
      of(
        ok([
          {
            imageId: 'img-new',
            fileName: 'foto.png',
            fileKey: 'key-1',
            uploadUrl: 'https://s3.example.com/put',
          },
        ]),
      ),
    );
    imageServiceMock.uploadToS3.mockReturnValue(of({ type: HttpEventType.Response }));
    imageServiceMock.confirmImages.mockReturnValue(of(ok([productImage({ id: 'img-new' })])));
    const file = new File(['x'], 'foto.png', { type: 'image/png' });

    selectFile(host, file);
    fixture.detectChanges();

    expect(imageServiceMock.uploadToS3).toHaveBeenCalledWith('https://s3.example.com/put', file);
    expect(imageServiceMock.confirmImages).toHaveBeenCalledWith('prod-1', [
      { imageId: 'img-new', fileKey: 'key-1' },
    ]);
    expect(toastMock.success).toHaveBeenCalledWith('foto.png subida exitosamente');
    expect(modal.uploadItems()[0].status).toBe('success');
    expect(modal.uploadItems()[0].imageId).toBe('img-new');
  });

  it('muestra el progreso mientras la imagen se está subiendo', () => {
    const { fixture, modal, host } = setup();
    imageServiceMock.generatePresignedUrls.mockReturnValue(
      of(
        ok([
          {
            imageId: 'img-new',
            fileName: 'foto.png',
            fileKey: 'key-1',
            uploadUrl: 'https://s3.example.com/put',
          },
        ]),
      ),
    );
    imageServiceMock.uploadToS3.mockReturnValue(
      of({ type: HttpEventType.UploadProgress, loaded: 40, total: 100 }),
    );

    selectFile(host, new File(['x'], 'foto.png', { type: 'image/png' }));
    fixture.detectChanges();

    expect(modal.uploadItems()[0].status).toBe('uploading');
    expect(host.textContent).toContain('40%');
  });

  it('deja la imagen en error cuando falla la generación de la URL pre-firmada', () => {
    const { fixture, modal, host } = setup();
    imageServiceMock.generatePresignedUrls.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500, statusText: 'Server Error' })),
    );

    selectFile(host, new File(['x'], 'foto.png', { type: 'image/png' }));
    fixture.detectChanges();

    expect(modal.uploadItems()[0].status).toBe('error');
    expect(host.textContent).toContain('Http failure response');
  });

  it('bloquea la selección al alcanzar el máximo de 10 imágenes', () => {
    const { fixture, modal, host } = setup();
    loadImages(
      Array.from({ length: 10 }, (_, index) =>
        productImage({
          id: `img-${index}`,
          thumbnailUrl: `https://cdn.example.com/thumb-${index}.jpg`,
          isMain: index === 0,
        }),
      ),
    );
    modal.loadExistingImages();
    fixture.detectChanges();

    expect(modal.isAtLimit()).toBe(true);
    expect(host.textContent).toContain('Máximo de imágenes alcanzado (10)');
    expect(host.querySelector<HTMLInputElement>('input[type="file"]')?.disabled).toBe(true);
  });
});
