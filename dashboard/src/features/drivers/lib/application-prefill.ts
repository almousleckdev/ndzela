import { splitPhone } from "@/lib/phone";
import { EMPTY_DRIVER, type Uploads } from "@/features/drivers/lib/driver-form";
import type { DriverFormValues } from "@/features/drivers/schemas/driver";
import { inquiriesService } from "@/features/inquiries/services/inquiries.service";
import type { Application, ApplicationFileKind } from "@/features/inquiries/types";

const EXTENSION: Record<string, string> = { "image/png": "png", "image/jpeg": "jpg", "application/pdf": "pdf" };

async function fetchUpload(id: string, kind: ApplicationFileKind, name: string): Promise<File | null> {
  try {
    const blob = await inquiriesService.applicationFile(id, kind);
    return new File([blob], `${name}.${EXTENSION[blob.type] ?? "bin"}`, { type: blob.type });
  } catch {
    return null;
  }
}

// What an accepted candidature already gives toward a new driver's file: its personal fields and the documents it collected.
export async function loadApplicationPrefill(applicationId: string, knownCodes: string[]): Promise<{ application: Application; values: DriverFormValues; uploads: Partial<Uploads>; phoneCode: string | null }> {
  const application = await inquiriesService.application(applicationId);
  const phone = splitPhone(application.phone, knownCodes);
  const values: DriverFormValues = {
    ...EMPTY_DRIVER,
    personal: {
      ...EMPTY_DRIVER.personal,
      firstName: application.firstName,
      lastName: application.lastName,
      phonePrimary: phone.number,
      email: application.email ?? "",
      birthDate: application.birthDate ?? "",
      city: application.city ?? "",
      address: application.address ?? "",
      licenceNumber: application.licenceNumber ?? "",
    },
  };
  const [photo, licence, id, addressProof] = await Promise.all([
    fetchUpload(applicationId, "photo", "photo"),
    fetchUpload(applicationId, "licence", "permis"),
    fetchUpload(applicationId, "id", "piece-identite"),
    application.hasAddressProof ? fetchUpload(applicationId, "address-proof", "casier-judiciaire") : Promise.resolve(null),
  ]);
  return { application, values, uploads: { photo, licence, id, addressProof }, phoneCode: phone.code };
}
