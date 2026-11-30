interface ResumoPontosProps {
  saldo: number
  pontosEmAnalise: number
}

// dois números lado a lado: saldo disponível e pontos em análise (usado no painel e no extrato)
function ResumoPontos({ saldo, pontosEmAnalise }: ResumoPontosProps) {
  return (
    <dl className="mx-auto mb-[3.2rem] grid max-w-[76rem] gap-[1.6rem] mobile-lg:grid-cols-2">
      <div className="flex flex-col items-center gap-[0.4rem] rounded-xl bg-card-dark-green p-[2.4rem] text-center shadow-cartao">
        <dt className="font-texto text-[1.5rem] text-card-green">Saldo de pontos</dt>
        <dd className="font-titulo text-[3.2rem] font-black text-text-light-yellow">{saldo} pts</dd>
      </div>
      <div className="flex flex-col items-center gap-[0.4rem] rounded-xl bg-card-light-yellow p-[2.4rem] text-center shadow-cartao">
        <dt className="font-texto text-[1.5rem] text-text-dark">Pontos em análise</dt>
        <dd className="font-titulo text-[3.2rem] font-black text-title">{pontosEmAnalise} pts</dd>
        <dd className="font-texto text-[1.3rem] text-text-dark">Entram no saldo se a equipe aprovar</dd>
      </div>
    </dl>
  )
}

export default ResumoPontos
