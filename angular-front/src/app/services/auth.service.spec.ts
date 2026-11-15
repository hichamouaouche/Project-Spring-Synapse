import { TestBed } from '@angular/core/testing';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let auth: AuthService;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({});
    auth = TestBed.inject(AuthService);
  });

  it('should reject wrong credentials', () => {
    expect(auth.login('admin', 'wrong')).toBe(false);
    expect(auth.isAuthenticated()).toBe(false);
  });

  it('should log in an admin', () => {
    expect(auth.login('admin', 'admin123')).toBe(true);
    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.isAdmin()).toBe(true);
  });

  it('should log in a simple user without admin rights', () => {
    expect(auth.login('user', 'user123')).toBe(true);
    expect(auth.isAdmin()).toBe(false);
  });

  it('should log out', () => {
    auth.login('admin', 'admin123');
    auth.logout();
    expect(auth.user()).toBeNull();
    expect(sessionStorage.getItem('ebank.session')).toBeNull();
  });
});
