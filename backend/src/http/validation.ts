import { z, type ZodSchema } from 'zod';
import { ValidationError } from '../errors/appError.js';

export function parseWithSchema<T>(schema: ZodSchema<T>, payload: unknown, source: string): T {
  const result = schema.safeParse(payload);
  if (!result.success) {
    const details = result.error.issues.map((issue) => ({
      field: issue.path.length > 0 ? `${source}.${issue.path.join('.')}` : source,
      message: issue.message,
    }));
    throw new ValidationError(`Invalid ${source}`, details);
  }
  return result.data;
}

export const slugParamSchema = z
  .object({
    slug: z
      .string()
      .trim()
      .min(2)
      .max(80)
      .regex(/^[a-z0-9-]+$/, 'Slug must contain lowercase letters, numbers, and hyphens only'),
  })
  .strict();

export const uuidParamSchema = (paramName: string) =>
  z
    .object({
      [paramName]: z.string().trim().uuid(`Invalid UUID for ${paramName}`),
    })
    .strict();

export const publicMenuQuerySchema = z
  .object({
    lang: z.enum(['EN', 'AM', 'OM']).optional().default('EN'),
    low_data: z.enum(['0', '1', 'true', 'false']).optional(),
  })
  .strict();

export const registerBodySchema = z
  .object({
    email: z.string().trim().email().max(200),
    password: z.string().min(8).max(128),
    fullName: z.string().trim().min(1).max(120),
    createNewBusiness: z.boolean().optional().default(false),
    businessName: z.string().trim().min(2).max(120).optional(),
    categoryCode: z.string().trim().min(2).max(60).regex(/^[A-Za-z0-9_-]+$/).optional(),
    businessAddress: z.string().trim().min(2).max(240).optional(),
    city: z.string().trim().min(2).max(80).optional(),
    phone: z.string().trim().min(5).max(32).optional(),
  })
  .strict()
  .superRefine((data, ctx) => {
    if (!data.createNewBusiness) return;
    for (const field of ['businessName', 'categoryCode', 'businessAddress', 'phone'] as const) {
      if (!data[field]) {
        ctx.addIssue({
          code: 'custom',
          path: [field],
          message: `${field} is required when createNewBusiness is true`,
        });
      }
    }
  });

export const loginBodySchema = z
  .object({
    email: z.string().trim().email().max(200),
    password: z.string().min(1).max(128),
  })
  .strict();

export const passwordResetRequestBodySchema = z
  .object({
    email: z.string().trim().email().max(200),
  })
  .strict();

export const updateBusinessProfileBodySchema = z
  .object({
    name: z.string().trim().min(2).max(120).optional(),
    taglineEn: z.string().trim().max(240).optional(),
    taglineAm: z.string().trim().max(240).optional(),
    taglineOm: z.string().trim().max(240).optional(),
    openingHours: z.string().trim().max(120).optional(),
    address: z.string().trim().max(240).optional(),
    phone: z.string().trim().max(32).optional(),
    whatsappHandle: z.string().trim().max(64).nullable().optional(),
    telegramHandle: z.string().trim().max(64).nullable().optional(),
    isOpen: z.boolean().optional(),
    directTelebirrNumber: z.string().trim().max(40).nullable().optional(),
    directCbeBirrNumber: z.string().trim().max(40).nullable().optional(),
    directCbeAccount: z.string().trim().max(40).nullable().optional(),
  })
  .strict();

const categoryFields = {
  nameEn: z.string().trim().min(1).max(120),
  nameAm: z.string().trim().max(120).optional(),
  nameOm: z.string().trim().max(120).optional(),
  sortOrder: z.number().int().min(0).max(100000).optional(),
  isVisible: z.boolean().optional(),
};

export const createCategoryBodySchema = z
  .object(categoryFields)
  .strict();

export const updateCategoryBodySchema = z
  .object({
    nameEn: categoryFields.nameEn.optional(),
    nameAm: categoryFields.nameAm,
    nameOm: categoryFields.nameOm,
    sortOrder: categoryFields.sortOrder,
    isVisible: categoryFields.isVisible,
  })
  .strict()
  .refine((data) => Object.values(data).some((value) => value !== undefined), {
    message: 'At least one category field must be provided',
  });

const productFields = {
  categoryId: z.string().uuid(),
  nameEn: z.string().trim().min(1).max(120),
  nameAm: z.string().trim().max(120).optional(),
  nameOm: z.string().trim().max(120).optional(),
  descriptionEn: z.string().trim().max(1000).optional(),
  descriptionAm: z.string().trim().max(1000).optional(),
  descriptionOm: z.string().trim().max(1000).optional(),
  ingredientsText: z.string().trim().max(1000).optional(),
  variantsText: z.string().trim().max(1000).nullable().optional(),
  priceEtbCents: z.number().int().positive().max(Number.MAX_SAFE_INTEGER),
  dietaryTag: z.enum(['NONE', 'FASTING', 'NON_FASTING']).optional(),
  isAvailable: z.boolean().optional(),
  sortOrder: z.number().int().min(0).max(100000).optional(),
};

export const createProductBodySchema = z
  .object(productFields)
  .strict();

export const updateProductBodySchema = z
  .object({
    categoryId: productFields.categoryId.optional(),
    nameEn: productFields.nameEn.optional(),
    nameAm: productFields.nameAm,
    nameOm: productFields.nameOm,
    descriptionEn: productFields.descriptionEn,
    descriptionAm: productFields.descriptionAm,
    descriptionOm: productFields.descriptionOm,
    ingredientsText: productFields.ingredientsText,
    variantsText: productFields.variantsText,
    priceEtbCents: productFields.priceEtbCents.optional(),
    dietaryTag: productFields.dietaryTag,
    isAvailable: productFields.isAvailable,
    sortOrder: productFields.sortOrder,
  })
  .strict()
  .refine((data) => Object.values(data).some((value) => value !== undefined), {
    message: 'At least one product field must be provided',
  });

export const bankSubmissionBodySchema = z
  .object({
    requestedPlanCode: z.enum(['PREMIUM', 'PREMIUM_PLUS']),
    bankName: z.string().trim().min(2).max(100),
    referenceCode: z.string().trim().min(4).max(80),
    amountEtbCents: z.number().int().nonnegative(),
    receiptStorageKey: z.string().trim().min(3).max(255),
  })
  .strict();

export const passwordResetConfirmBodySchema = z
  .object({
    token: z.string().trim().min(10).max(255),
    newPassword: z.string().min(8).max(128),
  })
  .strict();

export const googleAuthBodySchema = z
  .object({
    idToken: z.string().trim().min(20).max(4096),
  })
  .strict();
