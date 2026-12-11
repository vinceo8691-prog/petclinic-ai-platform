import type { ReactNode } from 'react'
import { Icon, type IconName } from './Icon'
import styles from './ui.module.css'

interface Props {
  title: string
  subtitle?: ReactNode
  actions?: ReactNode
  /** Small uppercase label above the title, e.g. the area of the app. */
  eyebrow?: string
  /** Icon shown in a tile beside the title. */
  icon?: IconName
  /** Heading level of the title: the page's main heading is an h1, a section's heading is an h2. */
  as?: 'h1' | 'h2'
  /** Id for the heading, so a section can name itself with aria-labelledby. */
  titleId?: string
}

export function PageHeader({ title, subtitle, actions, eyebrow, icon, as: Heading = 'h1', titleId }: Props) {
  return (
    <div className={styles.pageHeader}>
      <div>
        {eyebrow && (
          <p className={styles.eyebrow}>
            <span className={styles.eyebrowDot} aria-hidden="true" />
            {eyebrow}
          </p>
        )}
        <div className={styles.titleRow}>
          {icon && (
            <span className={styles.iconTile}>
              <Icon name={icon} size={22} />
            </span>
          )}
          <div>
            <Heading id={titleId}>{title}</Heading>
            {subtitle && <p className={styles.subtitle}>{subtitle}</p>}
          </div>
        </div>
      </div>
      {actions && <div className={styles.actions}>{actions}</div>}
    </div>
  )
}
