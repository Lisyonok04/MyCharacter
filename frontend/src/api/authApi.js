import Keycloak from 'keycloak-js';

export const session = new Keycloak({
  url: import.meta.env.VITE_KEYCLOAK_URL || 'http://localhost:8180',
  realm: 'mycharacter',
  clientId: 'mycharacter-web',
});

export const canAdminister = () => session.tokenParsed?.game_roles?.includes('game-admin');
const redirectUri = window.location.origin + '/';
export const initializeSession = () => session.init({
  onLoad: 'login-required', pkceMethod: 'S256',
  redirectUri: location.pathname === '/admin' ? location.origin + '/admin' : redirectUri, checkLoginIframe: false,
});
export const logout = () => session.logout({ redirectUri });
