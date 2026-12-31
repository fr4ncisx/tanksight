import type { FormEvent } from 'react';
import { messages } from '../../i18n/es-AR';
import type { ComplaintCategory } from '../../types/complaints';
import { FieldError } from '../FieldError';
import { SkeletonBlock, Spinner } from '../Loading';

interface NewComplaintFormProps {
  categories: ComplaintCategory[];
  categoriesLoading: boolean;
  categoryId: string;
  description: string;
  touched: Record<string, boolean>;
  errors: Record<string, string | undefined>;
  isSubmitting: boolean;
  onCategoryChange: (value: string) => void;
  onDescriptionChange: (value: string) => void;
  onBlurField: (field: 'categoryId' | 'description') => void;
  onSubmit: (event: FormEvent) => void;
}

export function NewComplaintForm({
  categories,
  categoriesLoading,
  categoryId,
  description,
  touched,
  errors,
  isSubmitting,
  onCategoryChange,
  onDescriptionChange,
  onBlurField,
  onSubmit
}: NewComplaintFormProps) {
  return (
    <article className="card sticky-form-card">
      <h2>{messages.citizen.newComplaint}</h2>
      <p className="muted">{messages.citizen.complaintHint}</p>
      {categoriesLoading ? (
        <div className="stack-list" style={{ gap: 12 }}>
          <SkeletonBlock height={40} width="100%" />
          <SkeletonBlock height={92} width="100%" />
          <SkeletonBlock height={38} width={140} />
        </div>
      ) : (
        <form className="form-grid" onSubmit={onSubmit} noValidate>
          <div className="field field-full">
            <label htmlFor="complaint-category">{messages.citizen.category}</label>
            <select
              id="complaint-category"
              className="select"
              value={categoryId}
              onChange={(e) => onCategoryChange(e.target.value)}
              onBlur={() => onBlurField('categoryId')}
              aria-invalid={Boolean(touched.categoryId && errors.categoryId)}
              aria-describedby={
                touched.categoryId && errors.categoryId ? 'complaint-category-error' : undefined
              }
            >
              <option value="">Elegir categoría</option>
              {categories.map((cat) => (
                <option key={cat.id} value={cat.id}>
                  {cat.name}
                </option>
              ))}
            </select>
            <FieldError
              id="complaint-category-error"
              message={touched.categoryId ? errors.categoryId : undefined}
            />
          </div>
          <div className="field field-full">
            <label htmlFor="complaint-desc">{messages.citizen.description}</label>
            <textarea
              id="complaint-desc"
              className="textarea"
              value={description}
              onChange={(e) => onDescriptionChange(e.target.value)}
              onBlur={() => onBlurField('description')}
              aria-invalid={Boolean(touched.description && errors.description)}
              aria-describedby={
                touched.description && errors.description ? 'complaint-desc-error' : undefined
              }
            />
            <FieldError
              id="complaint-desc-error"
              message={touched.description ? errors.description : undefined}
            />
          </div>
          <div className="field-full">
            <button type="submit" className="btn btn-primary" disabled={isSubmitting}>
              {isSubmitting && <Spinner />}
              <span>{messages.citizen.submitComplaint}</span>
            </button>
          </div>
        </form>
      )}
    </article>
  );
}
