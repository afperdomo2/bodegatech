import { Component, input, output, viewChild } from '@angular/core';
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
  searchChange = output<string>();

  private inputRef = viewChild<ElementRef<HTMLInputElement>>('searchField');

  onInput(event: Event): void {
    const target = event.target as HTMLInputElement;
    this.searchChange.emit(target.value);
  }

  clear(): void {
    this.searchChange.emit('');
    this.inputRef()?.nativeElement.focus();
  }
}
