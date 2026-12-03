import {
  Injectable,
  NotFoundException,
  BadRequestException,
  ForbiddenException,
} from '@nestjs/common';
import { PrismaService } from '../database/prisma.service';
import { UsersService } from './users.service';
import {
  CreateCourseDto,
  UpdateCourseDto,
  AddStudentDto,
} from '../dto/courses.dto';
import { User } from '../../prisma/generated/prisma/client';

const JOIN_CODE_ALPHABET = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';

const USER_PUBLIC_SELECT = {
  id: true,
  name: true,
  email: true,
  role: true,
  enrollmentId: true,
  displayName: true,
} as const;

function generateJoinCode(): string {
  let code = '';
  for (let i = 0; i < 7; i++) {
    code +=
      JOIN_CODE_ALPHABET[Math.floor(Math.random() * JOIN_CODE_ALPHABET.length)];
  }
  return code;
}

@Injectable()
export class CoursesService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly usersService: UsersService,
  ) {}

  async create(courseData: CreateCourseDto, teacherId: string) {
    await this.usersService.findTeacher(teacherId);

    const { emails, schedules, ...rest } = courseData;

    const course = await this.prisma.course.create({
      data: {
        ...rest,
        teacherId,
        joinCode: await this.uniqueJoinCode(),
        schedules: schedules
          ? {
              create: schedules.map((s) => ({
                dayOfWeek: s.dayOfWeek,
                startTime: s.startTime,
                endTime: s.endTime,
              })),
            }
          : undefined,
      },
      include: {
        teacher: { select: USER_PUBLIC_SELECT },
        students: true,
        schedules: true,
      },
    });

    if (emails && emails.length > 0) {
      await this.addStudentsByEmail(course.id, emails, teacherId);
    }

    return course;
  }

  async findAll(studentId?: string, teacherId?: string) {
    const where: any = {};
    if (studentId) {
      where.students = { some: { studentId } };
    }
    if (teacherId) {
      where.teacherId = teacherId;
    }

    const courses = await this.prisma.course.findMany({
      where,
      include: {
        teacher: { select: USER_PUBLIC_SELECT },
        students: {
          include: {
            student: { select: USER_PUBLIC_SELECT },
          },
        },
        schedules: true,
      },
    });

    // If teacher (no studentId filter), check for active class today
    if (!studentId) {
      const today = new Date();
      today.setHours(0, 0, 0, 0);
      const tomorrow = new Date(today);
      tomorrow.setDate(tomorrow.getDate() + 1);

      const coursesWithActive = await Promise.all(
        courses.map(async (course) => {
          const activeClass = await this.prisma.class.findFirst({
            where: {
              courseId: course.id,
              date: {
                gte: today,
                lt: tomorrow,
              },
            },
            orderBy: {
              date: 'desc',
            },
            select: { id: true },
          });

          const lastClass = await this.prisma.class.findFirst({
            where: {
              courseId: course.id,
            },
            orderBy: {
              date: 'desc',
            },
            select: { id: true },
          });

          return {
            ...course,
            activeClassId: activeClass?.id || null,
            lastClassId: lastClass?.id || null,
          };
        }),
      );

      return coursesWithActive;
    }

    return courses;
  }

  async findById(id: string) {
    const course = await this.prisma.course.findUnique({
      where: { id },
      include: {
        teacher: { select: USER_PUBLIC_SELECT },
        students: {
          include: {
            student: { select: USER_PUBLIC_SELECT },
          },
        },
        schedules: true,
        classes: true,
      },
    });

    if (!course) {
      throw new NotFoundException(`Course with ID ${id} not found`);
    }

    return course;
  }

  async findOne(id: string, user: User) {
    const course = await this.findById(id);

    if (user.role === 'TEACHER') {
      if (course.teacherId !== user.id) {
        throw new ForbiddenException('You are not the teacher of this course');
      }
      return course;
    }

    if (user.role === 'STUDENT') {
      const isEnrolled = (course as any).students.some(
        (s: any) => s.studentId === user.id,
      );
      if (!isEnrolled) {
        throw new ForbiddenException('You are not enrolled in this course');
      }

      // Fetch all attendance records so the student can see the roster
      const classesWithAttendance = await this.prisma.class.findMany({
        where: { courseId: id },
        include: {
          attendances: {
            include: {
              student: {
                select: { id: true, name: true, displayName: true },
              },
            },
          },
        },
      });

      return {
        ...course,
        classes: classesWithAttendance.map((c) => ({
          ...c,
          present: c.attendances.some((a) => a.studentId === user.id),
          presentCount: c.attendances.length,
        })),
      };
    }

    throw new ForbiddenException();
  }

  async update(id: string, data: UpdateCourseDto, teacherId: string) {
    const course = await this.findById(id);

    if (course.teacherId !== teacherId) {
      throw new ForbiddenException('You can only update your own courses');
    }

    return this.prisma.course.update({
      where: { id },
      data,
      include: {
        teacher: { select: USER_PUBLIC_SELECT },
        students: true,
      },
    });
  }

  async remove(id: string, teacherId: string) {
    const course = await this.findById(id);

    if (course.teacherId !== teacherId) {
      throw new ForbiddenException('You can only delete your own courses');
    }

    return this.prisma.course.delete({
      where: { id },
    });
  }

  async addStudent(courseId: string, data: AddStudentDto, teacherId: string) {
    // Verify course exists
    const course = await this.findById(courseId);

    if (course.teacherId !== teacherId) {
      throw new ForbiddenException(
        'You can only add students to your own courses',
      );
    }

    // Verify student exists and has STUDENT role
    await this.usersService.findStudent(data.studentId);

    // Check if already enrolled
    const existing = await this.prisma.studentCourse.findUnique({
      where: {
        studentId_courseId: {
          studentId: data.studentId,
          courseId,
        },
      },
    });

    if (existing) {
      throw new BadRequestException(
        'Student is already enrolled in this course',
      );
    }

    return this.prisma.studentCourse.create({
      data: {
        studentId: data.studentId,
        courseId,
      },
      include: {
        student: { select: USER_PUBLIC_SELECT },
        course: true,
      },
    });
  }

  /** Lets an enrolled student sign in from a new phone (lost, swapped, reset). */
  async releaseStudentDevice(
    courseId: string,
    studentId: string,
    teacherId: string,
  ) {
    const course = await this.findById(courseId);
    if (course.teacherId !== teacherId) {
      throw new ForbiddenException(
        'You can only manage students of your own courses',
      );
    }
    const enrollment = await this.prisma.studentCourse.findUnique({
      where: { studentId_courseId: { studentId, courseId } },
    });
    if (!enrollment) {
      throw new NotFoundException('Student is not enrolled in this course');
    }
    await this.usersService.releaseDevice(studentId);
  }

  async removeStudent(courseId: string, studentId: string, teacherId: string) {
    // Verify course exists
    const course = await this.findById(courseId);

    if (course.teacherId !== teacherId) {
      throw new ForbiddenException(
        'You can only remove students from your own courses',
      );
    }

    const enrollment = await this.prisma.studentCourse.findUnique({
      where: {
        studentId_courseId: {
          studentId,
          courseId,
        },
      },
    });

    if (!enrollment) {
      throw new NotFoundException('Student is not enrolled in this course');
    }

    return this.prisma.studentCourse.delete({
      where: {
        studentId_courseId: {
          studentId,
          courseId,
        },
      },
    });
  }

  async addStudentsByEmail(
    courseId: string,
    emails: string[],
    teacherId: string,
  ) {
    // Verify course exists
    const course = await this.findById(courseId);

    if (course.teacherId !== teacherId) {
      throw new ForbiddenException(
        'You can only add students to your own courses',
      );
    }

    // Validate emails and prepare user data
    const validEmails = new Set<string>();
    const usersToCreate: { email: string; name: string; role: any }[] = [];

    for (const email of emails) {
      try {
        const role = this.usersService.validateEmailAndGetRole(email);
        validEmails.add(email);

        // Prepare data for potential creation
        // STRICT CHECK: Only add if role is STUDENT
        // "Ele também não pode adicionar um email q não seja ccc como estudante"
        if (role === 'STUDENT') {
          usersToCreate.push({
            email,
            name: this.usersService.inferNameFromEmail(email),
            role,
          });
        }
      } catch (_error) {
        // Log or ignore invalid emails?
        // For now, ignoring invalid emails to allow partial success,
        // or should we fail?
        // If the user expects strict validation, maybe we should filter them out.
        // The implementation implies we only process valid ones.
      }
    }

    if (validEmails.size === 0) {
      throw new BadRequestException('No valid @ufcg.edu.br emails provided');
    }

    // Find existing users
    const existingUsers = await this.prisma.user.findMany({
      where: {
        email: {
          in: Array.from(validEmails),
        },
      },
    });

    const existingEmails = new Set(existingUsers.map((u) => u.email));
    const missingEmails = usersToCreate.filter(
      (u) => !existingEmails.has(u.email),
    );

    // Create missing users
    const newStudents = await Promise.all(
      missingEmails.map((u) =>
        this.prisma.user.create({
          data: {
            email: u.email,
            name: u.name,
            password: '',
            role: u.role,
          },
        }),
      ),
    );

    // Combine all users (existing + new)
    // Filter existing users to ensure they are actually students
    // "Ele também não pode adicionar um email q não seja ccc como estudante"
    const validExistingUsers = existingUsers.filter(
      (u) => u.role === 'STUDENT',
    );

    const allUsersToAdd = [...validExistingUsers, ...newStudents];

    if (allUsersToAdd.length === 0) {
      throw new BadRequestException('No valid users found or created');
    }

    const userIds = allUsersToAdd.map((s) => s.id);
    // Invalid or non-student e-mails, so the teacher sees who was left out
    const studentEmails = new Set(allUsersToAdd.map((u) => u.email));
    const skipped = emails.filter((e) => !studentEmails.has(e));

    // Check which students are already enrolled
    const existingEnrollments = await this.prisma.studentCourse.findMany({
      where: {
        courseId,
        studentId: {
          in: userIds,
        },
      },
      include: {
        student: { select: USER_PUBLIC_SELECT },
      },
    });

    const enrolledUserIds = new Set(
      existingEnrollments.map((e) => e.studentId),
    );

    // Filter out users already enrolled
    const studentsToEnroll = allUsersToAdd.filter(
      (s) => !enrolledUserIds.has(s.id),
    );

    if (studentsToEnroll.length === 0) {
      return { message: 'All users are already enrolled', added: [], skipped };
    }

    // Bulk create enrollments
    await this.prisma.studentCourse.createMany({
      data: studentsToEnroll.map((s) => ({
        courseId,
        studentId: s.id,
      })),
      skipDuplicates: true,
    });

    return {
      message: `${studentsToEnroll.length} students added successfully`,
      added: studentsToEnroll.map((s) => s.email),
      skipped,
    };
  }

  async findStudents(courseId: string, teacherId: string) {
    const course = await this.prisma.course.findUnique({
      where: { id: courseId },
      select: { teacherId: true },
    });

    if (!course) {
      throw new NotFoundException('Course not found');
    }

    if (course.teacherId !== teacherId) {
      throw new ForbiddenException();
    }

    const students = await this.prisma.studentCourse.findMany({
      where: { courseId },
      include: {
        student: { select: USER_PUBLIC_SELECT },
      },
    });

    return students.map((s) => s.student);
  }

  private async uniqueJoinCode(): Promise<string> {
    for (let attempt = 0; attempt < 10; attempt++) {
      const code = generateJoinCode();
      const existing = await this.prisma.course.findUnique({
        where: { joinCode: code },
        select: { id: true },
      });
      if (!existing) return code;
    }
    throw new BadRequestException('Could not generate a unique join code');
  }

  async joinByCode(code: string, user: User) {
    if (user.role !== 'STUDENT') {
      throw new ForbiddenException('Only students can join with a code');
    }

    const course = await this.prisma.course.findUnique({
      where: { joinCode: code.toUpperCase() },
      include: { students: true },
    });

    if (!course) {
      throw new NotFoundException('Invalid join code');
    }

    const alreadyEnrolled = course.students.some(
      (s) => s.studentId === user.id,
    );
    if (alreadyEnrolled) {
      throw new BadRequestException('You are already enrolled in this course');
    }

    await this.prisma.studentCourse.create({
      data: { studentId: user.id, courseId: course.id },
    });

    return this.findOne(course.id, user);
  }

  async rotateJoinCode(courseId: string, teacherId: string) {
    const course = await this.prisma.course.findUnique({
      where: { id: courseId },
      select: { teacherId: true },
    });

    if (!course) {
      throw new NotFoundException('Course not found');
    }

    if (course.teacherId !== teacherId) {
      throw new ForbiddenException(
        'You can only rotate the code of your own courses',
      );
    }

    const joinCode = await this.uniqueJoinCode();
    const updated = await this.prisma.course.update({
      where: { id: courseId },
      data: { joinCode },
      select: { id: true, joinCode: true },
    });

    return { joinCode: updated.joinCode };
  }
}
