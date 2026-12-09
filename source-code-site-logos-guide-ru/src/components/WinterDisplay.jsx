import { useSiteSettings } from '../site-settings.js'
import { useTheme } from '../theme.js'
import { useLanguage } from '../i18n.js'

export default function WinterDisplay() {
  const { newYear } = useSiteSettings()
  const theme = useTheme()
  const language = useLanguage()
  if (!newYear) return null

  return <aside className="winter-display">
    <div className="winter-display-inner container">
      <span className="winter-greeting">{language === 'en' ? 'Happy New Year!' : 'С Новым годом!'}</span>
      <img src={`/art/winter/${theme}.webp`} width="1280" height="456" alt=""
        decoding="async" loading="lazy" />
    </div>
    <div className="winter-banks" aria-hidden="true" />
  </aside>
}
