import Keycloak from 'keycloak-js';

export const session = new Keycloak({
  url: import.meta.env.VITE_KEYCLOAK_URL || 'http://localhost:8180',
  realm: 'mycharacter',
  clientId: 'mycharacter-web',
});

const redirectUri = window.location.origin + '/';
export const initializeSession = () => session.init({
  onLoad: 'login-required', pkceMethod: 'S256', redirectUri, checkLoginIframe: false,
});
export const logout = () => session.logout({ redirectUri });
