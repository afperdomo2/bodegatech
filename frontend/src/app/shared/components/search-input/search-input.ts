import { Component, DestroyRef, inject, input, output, viewChild } from '@angular/core';
import type { ElementRef } from '@angular/core';

@Component({
  selector: 'bt-search-input',
  standalone: true,
  imports: [],
  templateUrl: './search-input.html',
  styleUrl: './search-input.scss',
})
export class SearchInput {
  placeholder = input<string>('Buscar...');
  value = input<string>('');
  /** Etiqueta accesible del campo; el placeholder no sustituye a un label. */
  ariaLabel = input<string>('Buscar');
  /** Milisegundos de espera antes de emitir; 0 emite en cada tecla. */
  debounceMs = input<number>(0);
  searchChange = output<string>();

  private inputRef = viewChild<ElementRef<HTMLInputElement>>('searchField');
  private destroyRef = inject(DestroyRef);
  private timer: ReturnType<typeof setTimeout> | null = null;
  private pendingValue = '';

  constructor() {
    this.destroyRef.onDestroy(() => this.clearTimer());
  }

  onInput(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.clearTimer();

    if (this.debounceMs() <= 0) {
      this.emit(value);
      return;
    }

    this.pendingValue = value;
    this.timer = setTimeout(() => {
      this.timer = null;
      this.emit(this.pendingValue);
    }, this.debounceMs());
  }

  /** Emite de inmediato lo pendiente (se usa con Enter y al salir del campo). */
  flush(): void {
    if (this.timer === null) return;
    this.clearTimer();
    this.emit(this.pendingValue);
  }

  clear(): void {
    this.clearTimer();
    this.emit('');
    this.inputRef()?.nativeElement.focus();
  }

  private emit(value: string): void {
    this.pendingValue = '';
    this.searchChange.emit(value);
  }

  private clearTimer(): void {
    if (this.timer !== null) {
      clearTimeout(this.timer);
      this.timer = null;
    }
  }
}
