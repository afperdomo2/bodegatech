import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { Skeleton } from './skeleton';

describe('Skeleton', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Skeleton] }).compileComponents();
  });

  it('renders a single hidden bar by default', () => {
    const fixture = TestBed.createComponent(Skeleton);
    fixture.detectChanges();

    const group = fixture.debugElement.query(By.css('.bt-skeleton__group'))
      .nativeElement as HTMLElement;
    expect(group.getAttribute('aria-hidden')).toBe('true');
    expect(group.querySelectorAll('.bt-skeleton').length).toBe(1);
  });

  it('renders one bar per line for text, with a shorter last line', () => {
    const fixture = TestBed.createComponent(Skeleton);
    fixture.componentRef.setInput('variant', 'text');
    fixture.componentRef.setInput('lines', 3);
    fixture.detectChanges();

    const bars = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLElement>('.bt-skeleton'),
    );

    expect(bars.length).toBe(3);
    expect(bars[2].style.width).toBe('60%');
    expect(bars[0].style.height).toBe('0.75rem');
  });

  it('uses the circle radius for circle variants', () => {
    const fixture = TestBed.createComponent(Skeleton);
    fixture.componentRef.setInput('variant', 'circle');
    fixture.detectChanges();

    const bar = (fixture.nativeElement as HTMLElement).querySelector('.bt-skeleton');
    expect(bar?.classList.contains('bt-skeleton--circle')).toBe(true);
  });
});
