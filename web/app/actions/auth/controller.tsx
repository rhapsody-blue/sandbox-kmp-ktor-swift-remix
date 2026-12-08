import { getCsrfToken } from 'remix/middleware/csrf'
import { redirect } from 'remix/response/redirect'
import { createController } from 'remix/router'
import { Session } from 'remix/session'

import { errorKind, fieldErrors, isApiError } from '../../data/api-errors.ts'
import { AUTH_SESSION_KEY, NOTICE_FLASH_KEY } from '../../middleware/auth.ts'
import { routes } from '../../routes.ts'
import { LoginPage } from './login-page.tsx'

// Signing in stores the API's tokens in the session cookie (see `authentication()`); a failure shows
// the form again with the email kept (422), or an alert when the API can't be reached (500).

export const loginController = createController(routes.login, {
  actions: {
    index(context) {
      const notice = context.get(Session).get(NOTICE_FLASH_KEY)
      return context.render(
        <LoginPage
          email=""
          alert={typeof notice === 'string' ? notice : undefined}
          csrfToken={getCsrfToken(context)}
        />,
      )
    },

    async action(context) {
      const text = (name: string) => {
        const value = context.formData.get(name)
        return typeof value === 'string' ? value : ''
      }
      const email = text('email')
      const csrfToken = getCsrfToken(context)
      try {
        const authSession = await context.backend.signIn(email, text('password'))
        const session = context.get(Session)
        // A new session id on sign-in (session fixation).
        session.regenerateId()
        session.set(AUTH_SESSION_KEY, authSession)
        return redirect(routes.home.href(), 303)
      } catch (error) {
        if (isApiError(error, 'validation')) {
          const errors = fieldErrors(error.issues)
          return context.render(<LoginPage email={email} errors={errors} csrfToken={csrfToken} />, { status: 422 })
        }
        if (isApiError(error, 'unauthorized')) {
          return context.render(<LoginPage email={email} alert={error.userMessage} csrfToken={csrfToken} />, {
            status: 422,
          })
        }
        console.error(`auth.sign_in_failed error_kind=${errorKind(error)}`)
        const alert = isApiError(error, 'transport')
          ? error.userMessage
          : 'An unexpected error occurred. Please try again.'
        return context.render(<LoginPage email={email} alert={alert} csrfToken={csrfToken} />, { status: 500 })
      }
    },
  },
})
