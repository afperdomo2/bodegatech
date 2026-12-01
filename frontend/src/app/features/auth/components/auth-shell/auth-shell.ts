import { Component, input } from '@angular/core';
import { LogoMark } from '../../../../shared/components/logo-mark/logo-mark';

@Component({
  selector: 'bt-auth-shell',
  standalone: true,
  imports: [LogoMark],
  templateUrl: './auth-shell.html',
  styleUrl: './auth-shell.scss',
})
export class AuthShellComponent {
  title = input.required<string>();
  subtitle = input<string>('');

  readonly year = new Date().getFullYear();
}
