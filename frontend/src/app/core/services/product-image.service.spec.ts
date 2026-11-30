import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { of } from 'rxjs';
import { ProductImageService } from './product-image.service';
import { ApiService } from './api';
import { ok, productImage } from '../../../testing/fixtures';
import { mockApiService } from '../../../testing/mocks';

describe('ProductImageService', () => {
  let service: ProductImageService;
  let api: ReturnType<typeof mockApiService>;
  let http: HttpTestingController;

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [
        ProductImageService,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiService, useValue: api },
      ],
    });
    service = TestBed.inject(ProductImageService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('generatePresignedUrls hace POST con los nombres de archivo', () => {
    api.post.mockReturnValue(of(ok([])));

    service.generatePresignedUrls('prod-1', ['foto-1.jpg', 'foto-2.jpg']).subscribe();

    expect(api.post).toHaveBeenCalledWith('/products/prod-1/images/presigned', {
      fileNames: ['foto-1.jpg', 'foto-2.jpg'],
    });
  });

  it('uploadToS3 hace PUT directo a la URL pre-firmada con el archivo', () => {
    const file = new File(['imagen'], 'foto.jpg', { type: 'image/jpeg' });

    service.uploadToS3('https://s3.example.com/upload?sig=1', file).subscribe();

    const req = http.expectOne('https://s3.example.com/upload?sig=1');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toBe(file);
    expect(req.request.headers.get('Content-Type')).toBe('image/jpeg');
    req.flush({});
  });

  it('confirmImages hace POST con los items imageId/fileKey', () => {
    const items = [{ imageId: 'img-1', fileKey: 'products/prod-1/foto.jpg' }];
    api.post.mockReturnValue(of(ok([productImage()])));

    service.confirmImages('prod-1', items).subscribe();

    expect(api.post).toHaveBeenCalledWith('/products/prod-1/images/confirm', { items });
  });

  it('setMainImage hace PATCH con body vacío sobre set-main', () => {
    api.patch.mockReturnValue(of(void 0));

    service.setMainImage('prod-1', 'img-1').subscribe();

    expect(api.patch).toHaveBeenCalledWith('/products/prod-1/images/img-1/set-main', {});
  });

  it('deleteImage hace DELETE de la imagen del producto', () => {
    api.delete.mockReturnValue(of(void 0));

    service.deleteImage('prod-1', 'img-1').subscribe();

    expect(api.delete).toHaveBeenCalledWith('/products/prod-1/images/img-1');
  });

  it('getProductImages consulta las imágenes del producto', () => {
    api.get.mockReturnValue(of(ok([productImage()])));

    service.getProductImages('prod-1').subscribe();

    expect(api.get).toHaveBeenCalledWith('/products/prod-1/images');
  });
});
