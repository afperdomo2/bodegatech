import { TestBed } from '@angular/core/testing';
import { ImageThumbnail } from './image-thumbnail';

describe('ImageThumbnail', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [ImageThumbnail] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(ImageThumbnail);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    return { fixture, element };
  }

  it('muestra el placeholder cuando no hay URL', () => {
    const { element } = setup();

    expect(element.querySelector('img')).toBeNull();
    expect(element.querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe('image');
  });

  it('renderiza la imagen con src, alt y tamaño configurados', () => {
    const { fixture, element } = setup();
    fixture.componentRef.setInput('src', 'https://cdn.example.com/product.jpg');
    fixture.componentRef.setInput('alt', 'Laptop Lenovo');
    fixture.componentRef.setInput('size', 48);
    fixture.detectChanges();

    const img = element.querySelector('img') as HTMLImageElement;
    expect(img.getAttribute('src')).toBe('https://cdn.example.com/product.jpg');
    expect(img.getAttribute('alt')).toBe('Laptop Lenovo');
    const box = img.parentElement as HTMLElement;
    expect(box.style.width).toBe('48px');
    expect(box.style.height).toBe('48px');
  });

  it('usa el placeholder alternativo cuando no hay imagen', () => {
    const { fixture, element } = setup();
    fixture.componentRef.setInput('placeholder', 'inventory_2');
    fixture.detectChanges();

    expect(element.querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe(
      'inventory_2',
    );
  });

  it('muestra y oculta la vista previa al pasar el ratón', () => {
    const { fixture, element } = setup();
    fixture.componentRef.setInput('src', 'https://cdn.example.com/product.jpg');
    fixture.detectChanges();

    const box = element.querySelector('img')?.parentElement as HTMLElement;
    box.dispatchEvent(new MouseEvent('mouseenter'));
    fixture.detectChanges();
    expect(element.querySelectorAll('img').length).toBe(2);

    box.dispatchEvent(new MouseEvent('mouseleave'));
    fixture.detectChanges();
    expect(element.querySelectorAll('img').length).toBe(1);
  });
});
