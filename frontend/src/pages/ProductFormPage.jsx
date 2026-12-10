import { useEffect, useState } from 'react'
import { Alert, Button, NumberInput, Select, Stack, Text, Textarea, TextInput } from '@mantine/core'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { productsApi } from '../api/services'
import { ErrorState, LoadingState } from '../components/States'
import { PageHeader } from '../components/PageHeader'
import { useAuth } from '../features/auth/useAuth'
import { useProduct } from '../features/products/queries'
import { buildProductSchema, EMPTY_PRODUCT, toRequestBody } from '../features/products/productSchema'
import { rememberCreatedProduct } from '../features/vendor/createdProducts'
import { VendorStatusBanner } from '../features/vendor/VendorStatusBanner'
import { CATEGORIES, CATEGORY_LABELS, CLOTHING_SIZES } from '../utils/categories'

function ProductForm({ scope, product, isEdit }) {
  const { user } = useAuth()
  const isAdmin = scope === 'admin'
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const [saved, setSaved] = useState(false)
  const backTo = `/${scope}/products`

  const { register, control, handleSubmit, formState: { errors } } = useForm({
    resolver: zodResolver(buildProductSchema({ isEdit, isAdmin })),
    defaultValues: product ? {
      ...EMPTY_PRODUCT, name: product.name, description: product.description ?? '', category: product.category, price: Number(product.price),
      stock: product.stock, size: product.size ?? '', warrantyMonths: product.warrantyMonths ?? '', material: product.material ?? '', minAge: product.minAge ?? '',
    } : EMPTY_PRODUCT,
  })
  const category = useWatch({ control, name: 'category' })

  const save = useMutation({
    mutationFn: (values) => {
      const body = toRequestBody(values, { isEdit, isAdmin })
      return isEdit ? productsApi.update(product.id, body) : productsApi.create(body)
    },
    onSuccess: (savedProduct) => {
      setSaved(true)
      if (!isEdit && !isAdmin) rememberCreatedProduct(user.id, savedProduct.id)
      queryClient.invalidateQueries({ queryKey: ['products'] })
      queryClient.invalidateQueries({ queryKey: ['product'] })
      queryClient.invalidateQueries({ queryKey: ['reports'] })
    },
  })

  // Show the saved notice briefly, then return to the list. Cleared if the user leaves first.
  useEffect(() => {
    if (!saved) return undefined
    const timer = setTimeout(() => navigate(backTo), 900)
    return () => clearTimeout(timer)
  }, [saved, navigate, backTo])

  const numberField = (name, label, props = {}) => (
    <Controller name={name} control={control} render={({ field }) => (
      <NumberInput label={label} value={field.value} onChange={field.onChange} onBlur={field.onBlur} error={errors[name]?.message} hideControls {...props} />
    )} />
  )

  return (
    <form onSubmit={handleSubmit((values) => save.mutate(values))} noValidate>
      <PageHeader eyebrow={scope} title={isEdit ? 'Edit product' : 'New product'}
        actions={[<Button key="c" component={Link} to={backTo} variant="default">Cancel</Button>,
          <Button key="s" type="submit" loading={save.isPending} disabled={saved}>Save product</Button>]} />
      {scope === 'vendor' && <VendorStatusBanner status={user.vendorStatus} />}
      <div data-reveal className="bb-card" style={{ maxWidth: 760 }}>
        <Stack gap="sm">
          <Text className="bb-heading">Basic info</Text>
          <TextInput label="Product name" required error={errors.name?.message} {...register('name')} />
          <Textarea label="Description" autosize minRows={2} error={errors.description?.message} {...register('description')} />
          <Controller name="category" control={control} render={({ field }) => (
            <Select label="Category" required allowDeselect={false} data={CATEGORIES.map((c) => ({ value: c, label: CATEGORY_LABELS[c] }))}
              value={field.value} onChange={field.onChange} error={errors.category?.message} />
          )} />
          {numberField('price', 'Price (OMR)', { min: 0, decimalScale: 3, fixedDecimalScale: false, required: true })}
          {numberField('stock', 'Stock quantity', { min: 0, allowDecimal: false, disabled: isEdit,
            description: isEdit ? 'Stock is set when a product is created; the API does not change it on update.' : undefined })}
          {isAdmin && !isEdit && <TextInput label="Vendor ID" description="Required for admins. Find vendor IDs in Reports > Revenue by vendor." error={errors.vendorId?.message} {...register('vendorId')} />}

          <Text className="bb-heading" mt="sm">{CATEGORY_LABELS[category]} details</Text>
          {category === 'CLOTHES' && (
            <Controller name="size" control={control} render={({ field }) => (
              <Select label="Size" required data={CLOTHING_SIZES} value={field.value || null} onChange={(v) => field.onChange(v ?? '')} error={errors.size?.message} />
            )} />
          )}
          {category === 'ELECTRONICS' && numberField('warrantyMonths', 'Warranty (months)', { min: 1, allowDecimal: false, required: true, description: 'A 2% fee applies to electronics lines.' })}
          {category === 'FURNITURE' && <TextInput label="Material" required description="A flat 5 OMR fee applies per furniture line." error={errors.material?.message} {...register('material')} />}
          {category === 'TOYS' && numberField('minAge', 'Minimum age', { min: 0, max: 18, allowDecimal: false, required: true })}

          {save.error && <Alert color="red" radius="md" role="alert" title="Not saved">{save.error.message}</Alert>}
          {saved && <Alert color="green" radius="md" role="status">Product saved. Returning to the list.</Alert>}
        </Stack>
      </div>
    </form>
  )
}

export function ProductFormPage({ scope }) {
  const { id } = useParams()
  const isEdit = Boolean(id)
  const { data, isPending, error, refetch } = useProduct(id, { enabled: isEdit })

  if (isEdit && isPending) return <LoadingState label="Loading product" />
  if (isEdit && error) return <ErrorState error={error} onRetry={refetch} />
  return <ProductForm key={id ?? 'new'} scope={scope} product={data} isEdit={isEdit} />
}
