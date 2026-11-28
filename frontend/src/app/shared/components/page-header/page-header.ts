import { Component, input } from '@angular/core';

@Component({
  selector: 'bt-page-header',
  standalone: true,
  imports: [],
  templateUrl: './page-header.html',
  styleUrl: './page-header.scss',
})
export class PageHeader {
  title = input<string>('');
  subtitle = input<string>('');
  /** Reduce el margen inferior cuando el contenido siguiente tiene su propio espaciado. */
  compact = input<boolean>(false);
}
