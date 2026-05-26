/**
 * Extract the first image URL from a post's images field.
 */
export function coverUrl(post) {
  if (!post) return ''
  let url = ''
  if (Array.isArray(post.images) && post.images.length > 0) {
    url = post.images[0]
  } else if (typeof post.images === 'string') {
    try {
      const arr = JSON.parse(post.images)
      url = (Array.isArray(arr) && arr.length > 0) ? arr[0] : ''
    } catch { url = post.images }
  }
  if (!url) return ''
  if (typeof url === 'object' && url.url) url = url.url
  return String(url).startsWith('http') ? String(url) : `http://localhost:8082/uploads/${url}`
}

/**
 * Get the number of images in a post.
 */
export function imageCount(post) {
  if (!post) return 0
  if (Array.isArray(post.images)) return post.images.length
  if (typeof post.images === 'string') {
    try { const arr = JSON.parse(post.images); return Array.isArray(arr) ? arr.length : 0 } catch { return 0 }
  }
  return 0
}

/**
 * Format a number for display (10k+ → "1.0万").
 */
export function fmt(n) {
  if (n == null) return '0'
  const num = Number(n)
  if (isNaN(num)) return '0'
  return num > 10000 ? (num / 10000).toFixed(1) + '万' : String(num)
}
