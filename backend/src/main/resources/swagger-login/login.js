const form = document.querySelector('form');
const message = document.querySelector('[role="status"]');
const button = form.querySelector('button');

form.addEventListener('submit', async (event) => {
    event.preventDefault();
    button.disabled = true;
    message.textContent = 'Iniciando sesión…';
    const body = new URLSearchParams(new FormData(form));
    form.elements.namedItem('password').value = '';
    try {
        const tokenResponse = await fetch('/api/auth/csrf', { cache: 'no-store' });
        if (!tokenResponse.ok) {
            throw new Error('CSRF');
        }
        const { headerName, token } = await tokenResponse.json();
        const response = await fetch('/api/auth/login', { method: 'POST', headers: { [headerName]: token }, body });
        if (!response.ok) {
            message.textContent = 'No se pudo iniciar sesión. Revisa tus datos o vuelve a intentarlo.';
            return;
        }
        const session = await response.json();
        if (session.role === 'ADMIN') {
            window.location.assign('/swagger-ui/index.html');
        } else {
            message.textContent = 'Swagger UI requiere una cuenta ADMIN.';
        }
    } catch {
        message.textContent = 'No se pudo contactar con el backend.';
    } finally {
        button.disabled = false;
    }
});
