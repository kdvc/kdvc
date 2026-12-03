import {
  IsEmail,
  IsEnum,
  IsNotEmpty,
  IsOptional,
  IsString,
  MaxLength,
} from 'class-validator';
import { Role } from '../../prisma/generated/prisma/client';

/** Pictures are base64 data URIs; the app sends ≤512 px JPEGs (~100 KB). */
export const MAX_PICTURE_CHARS = 500_000;

export class CreateUserDto {
  @IsString()
  @IsNotEmpty()
  name: string;

  @IsEmail()
  email: string;

  @IsString()
  @IsNotEmpty()
  password: string;

  @IsEnum(Role)
  role: Role;
}

export class UpdateUserDto {
  @IsString()
  @IsOptional()
  name?: string;

  @IsString()
  @IsOptional()
  enrollmentId?: string;

  @IsString()
  @IsOptional()
  @MaxLength(MAX_PICTURE_CHARS)
  profilePicture?: string;

  @IsString()
  @IsOptional()
  displayName?: string;
}
