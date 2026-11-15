import { Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { ThemeService } from '../services/theme.service';
import { DEMO_USERS } from '../config/users.config';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule],
  templateUrl: './login.html',
  styleUrl: './login.css',
})
export class Login {
  private fb = inject(FormBuilder);
  private router = inject(Router);
  private auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);

  readonly returnUrl = input<string>(); // ?returnUrl= ajouté par authGuard

  protected readonly demoUsers = DEMO_USERS;
  protected readonly showPassword = signal(false);
  protected readonly errorMessage = signal('');

  protected readonly form = this.fb.nonNullable.group({
    username: ['', Validators.required],
    password: ['', Validators.required],
  });

  isInvalid(name: 'username' | 'password'): boolean {
    const control = this.form.controls[name];
    return control.invalid && control.touched;
  }

  fill(username: string, password: string) {
    this.form.setValue({ username, password });
    this.errorMessage.set('');
  }

  submit() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { username, password } = this.form.getRawValue();
    if (this.auth.login(username, password)) {
      this.router.navigateByUrl(this.returnUrl() || '/');
    } else {
      this.errorMessage.set("Nom d'utilisateur ou mot de passe incorrect.");
      this.form.controls.password.reset();
    }
  }
}
