import { useState } from 'react'
import { Alert, Badge, Button, PasswordInput, SegmentedControl, Stack, Text, TextInput } from '@mantine/core'
import { zodResolver } from '@hookform/resolvers/zod'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { useLocation, useNavigate } from 'react-router-dom'
import { authApi } from '../../api/services'
import { homeFor } from './roles'
import { loginSchema, signupSchema } from './schemas'
import { useAuth } from './useAuth'

function SignInForm({ notice }) {
  const { login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [serverError, setServerError] = useState(null)
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm({
    resolver: zodResolver(loginSchema), defaultValues: { email: '', password: '' },
  })

  const onSubmit = async ({ email, password }) => {
    setServerError(null)
    try {
      const me = await login(email.trim(), password)
      navigate(location.state?.from ?? homeFor(me), { replace: true })
    } catch (e) {
      setServerError(e.status === 401 ? 'Incorrect email or password.' : e.message)
    }
  }

  return (
    <form onSubmit={handleSubmit(onSubmit)} noValidate>
      <Stack gap="sm">
        <TextInput label="Email" placeholder="name@email.com" autoComplete="email" error={errors.email?.message} {...register('email')} />
        <PasswordInput label="Password" placeholder="Enter your password" autoComplete="current-password" error={errors.password?.message} {...register('password')} />
        {notice && <Alert color="green" radius="md" role="status">{notice}</Alert>}
        {serverError && <Alert color="red" radius="md" role="alert">{serverError}</Alert>}
        <Button type="submit" size="md" fullWidth loading={isSubmitting}>Sign in</Button>
      </Stack>
    </form>
  )
}

function RegisterForm({ onRegistered }) {
  const { login } = useAuth()
  const navigate = useNavigate()
  const [serverError, setServerError] = useState(null)
  const { register, control, handleSubmit, formState: { errors, isSubmitting } } = useForm({
    resolver: zodResolver(signupSchema), defaultValues: { email: '', password: '', accountType: 'CUSTOMER', shopName: '' },
  })
  const accountType = useWatch({ control, name: 'accountType' })

  const onSubmit = async (values) => {
    setServerError(null)
    const email = values.email.trim()
    try {
      await authApi.signup({
        email, password: values.password, accountType: values.accountType,
        ...(values.accountType === 'VENDOR' && { shopName: values.shopName.trim() }),
      })
    } catch (e) {
      setServerError(e.status === 409 ? 'An account with this email already exists.' : e.message)
      return
    }
    try {
      const me = await login(email, values.password)
      navigate(homeFor(me), { replace: true })
    } catch {
      onRegistered() // account exists but auto sign-in failed: send them to the sign-in tab
    }
  }

  return (
    <form onSubmit={handleSubmit(onSubmit)} noValidate>
      <Stack gap="sm">
        <div>
          <Text size="xs" c="dimmed" mb={4} id="acct-type">I am a</Text>
          <Controller name="accountType" control={control} render={({ field }) => (
            <SegmentedControl aria-labelledby="acct-type" radius="xl" color="bb" data={[{ value: 'CUSTOMER', label: 'Customer' }, { value: 'VENDOR', label: 'Vendor' }]}
              value={field.value} onChange={field.onChange} />
          )} />
        </div>
        <TextInput label="Email" placeholder="name@email.com" autoComplete="email" error={errors.email?.message} {...register('email')} />
        <PasswordInput label="Password" description="At least 8 characters" autoComplete="new-password" error={errors.password?.message} {...register('password')} />
        {accountType === 'VENDOR' && (
          <TextInput label="Shop name" error={errors.shopName?.message} {...register('shopName')} />
        )}
        {serverError && <Alert color="red" radius="md" role="alert">{serverError}</Alert>}
        <Button type="submit" size="md" fullWidth loading={isSubmitting}>Create account</Button>
        {accountType === 'VENDOR' && (
          <Text size="xs" c="dimmed"><Badge variant="light" color="yellow" mr={6}>Vendors</Badge>Vendor accounts are reviewed by an admin first.</Text>
        )}
      </Stack>
    </form>
  )
}

export function AuthPanel({ initialMode = 'login' }) {
  const [mode, setMode] = useState(initialMode)
  const [notice, setNotice] = useState(null)
  const changeMode = (next) => { setNotice(null); setMode(next) }
  return (
    <section data-reveal className="bb-card bb-glossy" aria-label="Account access">
      <h2 className="bb-display" style={{ fontSize: 'var(--text-section)', margin: '0 0 12px' }}>{mode === 'login' ? 'Welcome back' : 'Create your account'}</h2>
      <SegmentedControl mb="md" radius="xl" size="sm" fullWidth color="bb" value={mode} onChange={changeMode} aria-label="Sign in or register"
        data={[{ value: 'login', label: 'Sign in' }, { value: 'register', label: 'Register' }]} />
      {mode === 'login' ? <SignInForm notice={notice} /> : <RegisterForm onRegistered={() => { setNotice('Account created. Please sign in.'); setMode('login') }} />}
    </section>
  )
}
