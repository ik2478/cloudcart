export default function ProductImage({ product, className = '' }) {
  if (!product.imageUrl) {
    return <div className={`img-placeholder ${className}`}>No image</div>;
  }
  return <img className={className} src={product.imageUrl} alt={product.name} loading="lazy" />;
}
