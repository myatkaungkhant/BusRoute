import { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import './style.css';

function Field({ label, name, ...props }) {
  return (
    <label className="field">
      <span>{label}</span>
      <input name={name} required {...props} />
    </label>
  );
}

function AccountForm({ registering, onSignedIn }) {
  const [passwordError, setPasswordError] = useState('');
  const [notice, setNotice] = useState('');
  const [submissionError, setSubmissionError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  function handleInput(event) {
    setNotice('');
    setSubmissionError('');
    if (event.target.name === 'password' || event.target.name === 'confirmPassword') {
      setPasswordError('');
    }
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (submitting) {
      return;
    }

    const form = event.currentTarget;
    const fields = Object.fromEntries(new FormData(form));
    if (registering && fields.password !== fields.confirmPassword) {
      setPasswordError('Passwords must match.');
      form.elements.namedItem('confirmPassword').focus();
      return;
    }

    setNotice('');
    setSubmissionError('');
    setSubmitting(true);
    const failureMessage = registering
      ? 'Could not create the account. Please try again.'
      : 'Could not log in. Please try again.';
    try {
      const response = await fetch(registering ? '/api/accounts' : '/api/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(registering ? { ...fields, age: Number(fields.age) } : fields),
      });
      if (!response.ok) {
        const error = await response.json();
        setSubmissionError(error.message || failureMessage);
      } else if (registering) {
        form.reset();
        setNotice('Account created. You can now log in.');
      } else {
        const user = await response.json();
        form.reset();
        onSignedIn(user);
      }
    } catch {
      setSubmissionError(failureMessage);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} onInput={handleInput}>
      {registering ? (
        <>
          <Field label="Username" name="username" autoComplete="username" maxLength={64} pattern={'.*\\S.*'} />
          <Field label="Email" name="email" type="email" autoComplete="email" maxLength={254} />
          <div className="field-row">
            <Field label="Age" name="age" type="number" min="1" step="1" inputMode="numeric" />
            <label className="field">
              <span>Sex</span>
              <select name="sex" defaultValue="" required>
                <option value="" disabled>Select</option>
                <option value="male">Male</option>
                <option value="female">Female</option>
              </select>
            </label>
          </div>
          <Field label="Phone number" name="phone" type="tel" autoComplete="tel" maxLength={32} />
        </>
      ) : (
        <Field label="Email" name="email" type="email" autoComplete="username" maxLength={254} />
      )}

      <Field
        label="Password"
        name="password"
        type="password"
        autoComplete={registering ? 'new-password' : 'current-password'}
        minLength={registering ? 8 : undefined}
        maxLength={128}
      />
      {registering && (
        <div>
          <Field
            label="Confirm password"
            name="confirmPassword"
            type="password"
            autoComplete="new-password"
            maxLength={128}
            aria-invalid={Boolean(passwordError)}
            aria-describedby={passwordError ? 'password-error' : undefined}
          />
          {passwordError && <p id="password-error" className="error" role="alert">{passwordError}</p>}
        </div>
      )}

      <button type="submit" disabled={submitting}>
        {registering
          ? (submitting ? 'Creating account…' : 'Create account')
          : (submitting ? 'Logging in…' : 'Log in')}
      </button>
      {submissionError && <p className="error" role="alert">{submissionError}</p>}
      {notice && <p className="notice" role="status">{notice}</p>}
    </form>
  );
}

function App() {
  const [registering, setRegistering] = useState(() => window.location.hash === '#create-account');
  const [user, setUser] = useState(null);
  const [checkingSession, setCheckingSession] = useState(true);
  const [signingOut, setSigningOut] = useState(false);
  const [signOutError, setSignOutError] = useState('');
  const title = user ? 'Your account' : registering ? 'Create an account' : 'Log in';

  useEffect(() => {
    const controller = new AbortController();
    async function restoreSession() {
      try {
        const response = await fetch('/api/auth/me', { signal: controller.signal });
        if (response.ok) {
          setUser(await response.json());
        }
      } catch {
        // The login form remains available if the session check fails.
      } finally {
        if (!controller.signal.aborted) {
          setCheckingSession(false);
        }
      }
    }
    restoreSession();
    return () => controller.abort();
  }, []);

  async function signOut() {
    setSigningOut(true);
    setSignOutError('');
    try {
      const response = await fetch('/api/auth/logout', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: '{}',
      });
      if (!response.ok) {
        throw new Error('Sign-out failed');
      }
      window.location.hash = '#login';
      setRegistering(false);
      setUser(null);
    } catch {
      setSignOutError('Could not sign out. Please try again.');
    } finally {
      setSigningOut(false);
    }
  }

  useEffect(() => {
    function updateScreen() {
      setRegistering(window.location.hash === '#create-account');
    }

    window.addEventListener('hashchange', updateScreen);
    return () => window.removeEventListener('hashchange', updateScreen);
  }, []);

  useEffect(() => {
    document.title = title + ' | BusRoute';
  }, [title]);

  return (
    <main className="account-layout">
      <aside className="brand-panel">
        <a className="brand" href="#login">
          <span className="brand-mark" aria-hidden="true">
            <span />
          </span>
          BusRoute
        </a>
      </aside>

      <section className="account-panel" aria-labelledby="account-title">
        <div className="account-content">
          <h1 id="account-title">{title}</h1>
          {checkingSession ? (
            <p role="status">Checking session…</p>
          ) : user ? (
            <>
              <p>Signed in as <strong>{user.username}</strong>.</p>
              <button type="button" onClick={signOut} disabled={signingOut}>
                {signingOut ? 'Signing out…' : 'Sign out'}
              </button>
              {signOutError && <p className="error" role="alert">{signOutError}</p>}
            </>
          ) : (
            <>
              <AccountForm key={registering ? 'register' : 'login'} registering={registering} onSignedIn={setUser} />
              <p className="switch-screen">
                {registering ? 'Already have an account?' : 'New to BusRoute?'}{' '}
                <a href={registering ? '#login' : '#create-account'}>
                  {registering ? 'Log in' : 'Create an account'}
                </a>
              </p>
            </>
          )}
        </div>
      </section>
    </main>
  );
}

createRoot(document.getElementById('root')).render(<App />);
