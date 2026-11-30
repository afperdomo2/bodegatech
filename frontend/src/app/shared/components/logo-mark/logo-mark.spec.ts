import { TestBed } from '@angular/core/testing';
import { LogoMark } from './logo-mark';

describe('LogoMark', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [LogoMark] }).compileComponents();
  });

  it('dibuja la marca completa con tile y monograma menta', () => {
    const fixture = TestBed.createComponent(LogoMark);
    fixture.detectChanges();
    const svg = (fixture.nativeElement as HTMLElement).querySelector('svg') as SVGElement;

    expect(svg.getAttribute('width')).toBe('40');
    expect(svg.getAttribute('height')).toBe('40');
    expect(svg.getAttribute('aria-hidden')).toBe('true');
    expect(svg.querySelector('rect')).toBeTruthy();
    expect(svg.querySelector('path')?.getAttribute('stroke')).toBe('#6ffbbe');
  });

  it('dibuja solo el monograma en variante mono con currentColor', () => {
    const fixture = TestBed.createComponent(LogoMark);
    fixture.componentRef.setInput('variant', 'mono');
    fixture.componentRef.setInput('size', 24);
    fixture.detectChanges();
    const svg = (fixture.nativeElement as HTMLElement).querySelector('svg') as SVGElement;

    expect(svg.getAttribute('width')).toBe('24');
    expect(svg.querySelector('rect')).toBeNull();
    expect(svg.querySelector('path')?.getAttribute('stroke')).toBe('currentColor');
  });
});
