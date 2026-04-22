export function validatePasswordStrength(password: string): number {
  let strength = 0
  if (password.length >= 6) strength++
  if (/[0-9]/.test(password)) strength++
  if (/[A-Z]/.test(password)) strength++
  if (/[a-z]/.test(password)) strength++
  if (/[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?]/.test(password)) strength++
  return strength
}

// 密码是否满足注册/修改要求：至少6字符 + 数字/大写/小写/特殊符号中至少3种
export function isPasswordStrongEnough(password: string): boolean {
  if (password.length < 6) return false
  let typesCount = 0
  if (/[0-9]/.test(password)) typesCount++
  if (/[A-Z]/.test(password)) typesCount++
  if (/[a-z]/.test(password)) typesCount++
  if (/[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?]/.test(password)) typesCount++
  return typesCount >= 3
}

export function formatDate(dateStr: string | null): string {
  if (!dateStr) return '-'
  const date = new Date(dateStr)
  return date.toLocaleDateString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  })
}

export function getAvatarPlaceholder(name: string): string {
  return `https://api.dicebear.com/7.x/initials/svg?seed=${encodeURIComponent(name)}&backgroundColor=7545E6&textColor=ffffff`
}
