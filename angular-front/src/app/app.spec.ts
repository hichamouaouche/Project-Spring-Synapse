import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { Subject } from 'rxjs';
import { App } from './app';
import { AuthService } from './services/auth.service';
import { AppUser } from './model/user.model';
import { RealtimeService } from './services/realtime.service';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        // pas de vraie connexion temps réel dans les tests
        { provide: RealtimeService, useValue: { start() {}, stop() {}, dismiss() {}, toasts: () => [], notification$: new Subject(), creditChanged$: new Subject(), reconnected$: new Subject() } },
      ],
    }).compileComponents();
  });

  // Simule un utilisateur déjà authentifié par Keycloak
  const login = (user: AppUser) => TestBed.inject(AuthService).user.set(user);

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('should hide the navbar when nobody is logged in', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).querySelector('.navbar')).toBeNull();
  });

  it('should show the client menu (credit requests, notifications) but not the bank management', async () => {
    login({ id: '1', username: 'hicham', fullName: 'Hicham Ouaouche', role: 'CLIENT' });
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Hicham Ouaouche');
    expect(text).toContain('Mes demandes');
    expect(text).toContain('Notifications');
    expect(text).toContain('Mon Telegram');
    expect(text).not.toContain('Assistant IA'); // l'assistant (outils clients/comptes) est reserve aux conseillers
    expect(text).not.toContain('Tableau de bord');
    expect(text).not.toContain('Clients');
  });

  it('should give a newly registered user only the account opening page', async () => {
    login({ id: '3', username: 'nouveau', fullName: 'Nouveau Client', role: 'PENDING' });
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Ouverture de compte');
    expect(text).not.toContain('Mes demandes');
    expect(text).not.toContain('Tableau de bord');
  });

  it('should show the advisor menu (requests, dashboard, customers)', async () => {
    login({ id: '2', username: 'conseiller1', fullName: 'Karim Alaoui', role: 'CONSEILLER' });
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Demandes de crédit');
    expect(text).toContain('Tableau de bord');
    expect(text).toContain('Clients');
    expect(text).toContain('Assistant IA');
    expect(text).not.toContain('Mes demandes');
  });

  it('should show the risk analyst only the large credits to validate', async () => {
    login({ id: '4', username: 'analyste1', fullName: 'Omar Tazi', role: 'ANALYSTE' });
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Gros crédits à valider');
    expect(text).toContain('Analyste risque');
    expect(text).not.toContain('Clients');
    expect(text).not.toContain('Assistant IA');
    expect(text).not.toContain('Ouverture de compte');
  });
});
