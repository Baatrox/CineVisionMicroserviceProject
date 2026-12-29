import { Field, useField } from 'formik'
import React from 'react'

export default function KaanKaplanCheckBox({...props}) {

    const [field] = useField(props)

  return (
    
    <Field {...field} {...props} />
  )
}
