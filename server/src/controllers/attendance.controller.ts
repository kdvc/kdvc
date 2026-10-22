import {
  Body,
  Controller,
  Get,
  Param,
  ParseIntPipe,
  Post,
  Req,
} from '@nestjs/common';
import {
  ApiBody,
  ApiOperation,
  ApiParam,
  ApiResponse,
  ApiTags,
} from '@nestjs/swagger';
import { Request } from 'express';
import { Authenticated } from '../auth/authenticated.decorator';
import { Role } from '../../prisma/generated/prisma/enums';
import { ClassesService } from '../services/classes.service';
import { RegisterByCodeDto } from '../dto/classes.dto';

@ApiTags('attendance')
@Controller()
export class AttendanceController {
  constructor(private readonly classesService: ClassesService) {}

  @Get('beacons/:beaconId')
  @Authenticated(Role.STUDENT)
  @ApiOperation({
    summary: 'Resolve a BLE beacon id into its open class (enrolled only)',
  })
  @ApiParam({ name: 'beaconId', example: 123456789 })
  @ApiResponse({
    status: 200,
    description: '{ classId, courseId, topic, registered, blocked }',
  })
  @ApiResponse({ status: 404, description: 'No open class for this beacon' })
  resolveBeacon(
    @Param('beaconId', ParseIntPipe) beaconId: number,
    @Req() { user }: Request,
  ) {
    return this.classesService.resolveBeacon(beaconId, user);
  }

  @Post('attendance/code')
  @Authenticated(Role.STUDENT)
  @ApiOperation({
    summary: 'Register presence with the 6-digit code shown by the teacher',
  })
  @ApiBody({
    schema: {
      type: 'object',
      properties: { code: { type: 'string', example: '042137' } },
      required: ['code'],
    },
  })
  @ApiResponse({ status: 201, description: 'Attendance registered' })
  @ApiResponse({
    status: 403,
    description: 'Invalid or expired code, or blocked by the teacher',
  })
  registerByCode(@Body() body: RegisterByCodeDto, @Req() { user }: Request) {
    return this.classesService.registerWithCode(body.code, user.id);
  }
}
