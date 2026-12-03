import {
  Controller,
  Get,
  Post,
  Body,
  Patch,
  Param,
  Delete,
  Req,
  Query,
  BadRequestException,
  DefaultValuePipe,
  ParseBoolPipe,
} from '@nestjs/common';
import {
  ApiTags,
  ApiOperation,
  ApiResponse,
  ApiParam,
  ApiBody,
  ApiQuery,
} from '@nestjs/swagger';
import { ClassesService } from '../services/classes.service';
import {
  CreateClassDto,
  UpdateClassDto,
  RegisterAttendanceDto,
} from '../dto/classes.dto';
import { Authenticated } from '../auth/authenticated.decorator';
import { Role } from '../../prisma/generated/prisma/enums';
import { Request } from 'express';

@ApiTags('classes')
@Controller('classes')
export class ClassesController {
  constructor(private readonly classesService: ClassesService) {}

  @Post()
  @Authenticated(Role.TEACHER)
  @ApiOperation({ summary: 'Create a new class session' })
  @ApiBody({
    description: 'Class data',
    schema: {
      type: 'object',
      properties: {
        topic: { type: 'string', example: 'Introduction to Variables' },
        date: {
          type: 'string',
          format: 'date-time',
          example: '2024-01-15T10:00:00Z',
        },
        courseId: {
          type: 'string',
          example: '123e4567-e89b-12d3-a456-426614174000',
        },
      },
      required: ['topic', 'date', 'courseId'],
    },
  })
  @ApiResponse({ status: 201, description: 'Class created successfully' })
  @ApiResponse({ status: 400, description: 'Invalid input data' })
  @ApiResponse({ status: 404, description: 'Course not found' })
  create(@Body() createClassDto: CreateClassDto, @Req() { user }: Request) {
    return this.classesService.create(createClassDto, user);
  }

  @Get(':id')
  @Authenticated()
  @ApiOperation({ summary: 'Get a class by ID' })
  @ApiParam({
    name: 'id',
    description: 'Class ID',
    example: '123e4567-e89b-12d3-a456-426614174000',
  })
  @ApiResponse({
    status: 200,
    description: 'Class found with course and attendance details',
  })
  @ApiResponse({ status: 403, description: 'Not allowed to view this class' })
  @ApiResponse({ status: 404, description: 'Class not found' })
  findOne(@Param('id') id: string, @Req() { user }: Request) {
    return this.classesService.findOneForUser(id, user);
  }

  @Get(':id/attendance')
  @Authenticated()
  @ApiOperation({
    summary: 'List present students of a class (own course only)',
  })
  @ApiParam({
    name: 'id',
    description: 'Class ID',
    example: '123e4567-e89b-12d3-a456-426614174000',
  })
  @ApiResponse({
    status: 200,
    description: 'Attendance list with student id and name',
  })
  @ApiResponse({ status: 403, description: 'Not allowed to view this class' })
  @ApiResponse({ status: 404, description: 'Class not found' })
  attendanceList(@Param('id') id: string, @Req() { user }: Request) {
    return this.classesService.attendanceList(id, user);
  }

  @Patch(':id')
  @Authenticated(Role.TEACHER)
  @ApiOperation({ summary: 'Update a class' })
  @ApiParam({
    name: 'id',
    description: 'Class ID',
    example: '123e4567-e89b-12d3-a456-426614174000',
  })
  @ApiBody({
    description: 'Class data to update',
    schema: {
      type: 'object',
      properties: {
        topic: { type: 'string', example: 'Advanced Variables' },
        date: {
          type: 'string',
          format: 'date-time',
          example: '2024-01-15T14:00:00Z',
        },
        courseId: {
          type: 'string',
          example: '123e4567-e89b-12d3-a456-426614174000',
        },
      },
    },
  })
  @ApiResponse({ status: 200, description: 'Class updated successfully' })
  @ApiResponse({ status: 404, description: 'Class not found' })
  update(
    @Param('id') id: string,
    @Body() updateClassDto: UpdateClassDto,
    @Req() { user }: Request,
  ) {
    return this.classesService.update(id, updateClassDto, user);
  }

  @Delete(':id')
  @Authenticated(Role.TEACHER)
  @ApiOperation({ summary: 'Delete a class' })
  @ApiParam({
    name: 'id',
    description: 'Class ID',
    example: '123e4567-e89b-12d3-a456-426614174000',
  })
  @ApiResponse({ status: 200, description: 'Class deleted successfully' })
  @ApiResponse({ status: 404, description: 'Class not found' })
  remove(@Param('id') id: string, @Req() { user }: Request) {
    return this.classesService.remove(id, user);
  }

  @Post(':id/session/start')
  @Authenticated(Role.TEACHER)
  @ApiOperation({
    summary:
      'Open attendance and get the beacon config (beaconId, secret, slotSeconds, serverTime)',
  })
  @ApiParam({ name: 'id', description: 'Class ID' })
  @ApiResponse({ status: 201, description: 'Attendance session opened' })
  @ApiResponse({ status: 403, description: 'Not the teacher of this course' })
  startSession(@Param('id') id: string, @Req() { user }: Request) {
    return this.classesService.startSession(id, user);
  }

  @Post(':id/session/stop')
  @Authenticated(Role.TEACHER)
  @ApiOperation({ summary: 'Close attendance for a class' })
  @ApiParam({ name: 'id', description: 'Class ID' })
  @ApiResponse({ status: 201, description: 'Attendance session closed' })
  stopSession(@Param('id') id: string, @Req() { user }: Request) {
    return this.classesService.stopSession(id, user);
  }

  @Post(':id/attendance')
  @Authenticated()
  @ApiOperation({
    summary:
      'Register student attendance. Teachers provide studentId; students are registered automatically.',
  })
  @ApiParam({
    name: 'id',
    description: 'Class ID',
    example: '123e4567-e89b-12d3-a456-426614174000',
  })
  @ApiBody({
    description:
      'Student attendance data (studentId optional for students — uses own ID)',
    schema: {
      type: 'object',
      properties: {
        studentId: {
          type: 'string',
          example: '123e4567-e89b-12d3-a456-426614174001',
          description: 'Required for teachers, ignored for students',
        },
        token: {
          type: 'string',
          example: '0a1b2c3d4e5f',
          description:
            'Required for students: current BLE beacon token (12 hex chars)',
        },
      },
    },
  })
  @ApiResponse({
    status: 201,
    description: 'Attendance registered successfully',
  })
  @ApiResponse({
    status: 400,
    description:
      'Student not enrolled in course or attendance already registered',
  })
  @ApiResponse({
    status: 403,
    description:
      'Student token invalid/expired, attendance not open, or student blocked by the teacher',
  })
  @ApiResponse({ status: 404, description: 'Class or student not found' })
  registerAttendance(
    @Param('id') id: string,
    @Body() body: RegisterAttendanceDto,
    @Req() req: Request,
  ) {
    if (req.user.role === Role.STUDENT) {
      return this.classesService.registerWithToken(id, req.user.id, body.token);
    }
    if (!body.studentId) {
      throw new BadRequestException(
        'studentId is required for teacher requests',
      );
    }
    return this.classesService.markPresentByTeacher(
      id,
      body.studentId,
      req.user,
    );
  }

  @Delete(':id/attendance/:studentId')
  @Authenticated(Role.TEACHER)
  @ApiOperation({ summary: 'Remove student attendance from a class' })
  @ApiParam({
    name: 'id',
    description: 'Class ID',
    example: '123e4567-e89b-12d3-a456-426614174000',
  })
  @ApiParam({
    name: 'studentId',
    description: 'Student ID',
    example: '123e4567-e89b-12d3-a456-426614174001',
  })
  @ApiQuery({
    name: 'block',
    required: false,
    type: Boolean,
    description:
      'Also block the student from registering again in this class (lifted when the teacher marks them present)',
  })
  @ApiResponse({ status: 200, description: 'Attendance removed successfully' })
  @ApiResponse({ status: 404, description: 'Class or attendance not found' })
  removeAttendance(
    @Param('id') id: string,
    @Param('studentId') studentId: string,
    @Query('block', new DefaultValuePipe(false), ParseBoolPipe) block: boolean,
    @Req() { user }: Request,
  ) {
    return this.classesService.removeAttendance(id, studentId, block, user);
  }
}
