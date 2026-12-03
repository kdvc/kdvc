import {
  IsDateString,
  IsNotEmpty,
  IsOptional,
  IsString,
  IsUUID,
  Matches,
} from 'class-validator';

export class CreateClassDto {
  @IsString()
  @IsNotEmpty()
  topic: string;

  @IsDateString()
  date: Date;

  @IsUUID()
  courseId: string;
}

export class UpdateClassDto {
  @IsString()
  @IsNotEmpty()
  @IsOptional()
  topic?: string;

  @IsDateString()
  @IsOptional()
  date?: Date;

  @IsUUID()
  @IsOptional()
  courseId?: string;
}

export class RegisterAttendanceDto {
  @IsUUID()
  @IsOptional()
  studentId?: string;

  /** Current BLE token (12 hex chars). Required for students. */
  @Matches(/^[0-9a-fA-F]{12}$/)
  @IsOptional()
  token?: string;
}

export class RegisterByCodeDto {
  @Matches(/^\d{6}$/)
  code: string;
}
