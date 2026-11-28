import { Component, input } from '@angular/core';

/**
 * Marca gráfica de BodegaTech (monograma "B").
 *
 * `brand` dibuja el monograma menta sobre el tile verde bosque; `mono` dibuja
 * solo el monograma con `currentColor` para colocarlo sobre un fondo propio.
 */
@Component({
  selector: 'bt-logo-mark',
  standalone: true,
  imports: [],
  templateUrl: './logo-mark.html',
  styleUrl: './logo-mark.scss',
})
export class LogoMark {
  size = input(40);
  variant = input<'brand' | 'mono'>('brand');
}
