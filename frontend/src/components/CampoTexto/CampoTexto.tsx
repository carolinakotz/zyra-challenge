import { useEffect, useRef, useState } from 'react'
import type { UseFormRegisterReturn } from 'react-hook-form'

interface CampoTextoProps {
  id: string
  label: string
  type?: 'text' | 'email' | 'tel' | 'number' | 'password'
  placeholder?: string
  autoComplete?: string
  // retorno do register('campo', regras) do react-hook-form
  register: UseFormRegisterReturn
  erro?: string
  // só para type="number": valor mínimo e passo das setinhas (ex.: de 50 em 50)
  min?: number
  step?: number
}

// campo de uma linha com rótulo e mensagem de erro logo abaixo
// campo de senha ganha o botão de olho para mostrar ou esconder o que foi digitado
function CampoTexto({ id, label, type = 'text', placeholder, autoComplete, register, erro, min, step }: CampoTextoProps) {
  const idErro = `erro-${id}`
  const ehSenha = type === 'password'
  // a senha começa sempre escondida
  const [senhaVisivel, setSenhaVisivel] = useState(false)
  const caixaRef = useRef<HTMLDivElement>(null)

  // ao enviar o formulário, a senha volta a ficar escondida:
  // assim ela não fica exposta na tela se a pessoa se afastar do computador
  useEffect(() => {
    if (!ehSenha) return
    const formulario = caixaRef.current?.closest('form')
    if (!formulario) return

    const esconder = () => setSenhaVisivel(false)
    formulario.addEventListener('submit', esconder)
    return () => formulario.removeEventListener('submit', esconder)
  }, [ehSenha])

  return (
    <div ref={caixaRef} className="flex flex-col gap-[0.8rem]">
      <label htmlFor={id} className="font-texto text-[1.5rem] font-medium text-title">
        {label}
      </label>
      <div className="relative">
        <input
          id={id}
          type={ehSenha && senhaVisivel ? 'text' : type}
          placeholder={placeholder}
          autoComplete={autoComplete}
          min={min}
          step={step}
          aria-invalid={Boolean(erro)}
          aria-describedby={erro ? idErro : undefined}
          className={`w-full rounded-[10rem] border-[1.5px] bg-transparent px-[2rem] py-[1.2rem] font-texto text-[1.4rem] text-text-dark outline-none transition-[border-color,box-shadow] duration-[250ms] placeholder:text-separator-light focus:border-nav focus:shadow-foco-campo ${
            erro ? 'border-erro shadow-erro-campo' : 'border-separator-dark'
          } ${ehSenha ? 'pr-[5.2rem]' : ''}`}
          {...register}
        />
        {/* type="button": clicar no olho não envia o formulário */}
        {ehSenha && (
          <button
            type="button"
            onClick={() => setSenhaVisivel((atual) => !atual)}
            aria-label={senhaVisivel ? 'Ocultar senha' : 'Mostrar senha'}
            aria-controls={id}
            className="absolute top-1/2 right-[1.2rem] flex h-[3.2rem] w-[3.2rem] -translate-y-1/2 items-center justify-center rounded-full text-icon transition-colors duration-200 hover:text-nav focus-visible:outline-2 focus-visible:outline-nav"
          >
            <i className={`fa-solid ${senhaVisivel ? 'fa-eye-slash' : 'fa-eye'} text-[1.6rem]`} aria-hidden="true" />
          </button>
        )}
      </div>
      {/* min-h reserva o espaço da mensagem, para o formulário não pular quando o erro aparece */}
      <small id={idErro} role="alert" className="min-h-[1.6rem] font-texto text-[1.2rem] text-erro">
        {erro}
      </small>
    </div>
  )
}

export default CampoTexto
