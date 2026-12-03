-- AlterTable
ALTER TABLE "Class" ADD COLUMN "beaconId" INTEGER,
ADD COLUMN "beaconSecret" BYTEA,
ADD COLUMN "attendanceOpenUntil" TIMESTAMP(3);

-- CreateIndex
CREATE UNIQUE INDEX "Class_beaconId_key" ON "Class"("beaconId");
