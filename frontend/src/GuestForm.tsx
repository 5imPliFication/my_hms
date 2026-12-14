import { useEffect, useRef, useState, type FormEvent } from 'react';
import type { Gender, Guest, GuestInput, IdType } from './api';
import { GENDER_LABEL, ID_TYPE_LABEL, dobToIso, isoToDob } from './labels';

interface Props {
  /** The guest being edited, or null for a new one. */
  guest: Guest | null;
  busy: boolean;
  onSave: (input: GuestInput) => void;
  onCancel: () => void;
}

const ID_TYPES = Object.keys(ID_TYPE_LABEL) as IdType[];
const GENDERS = Object.keys(GENDER_LABEL) as Gender[];

const NAME_REQUIRED = 'Vui lòng nhập họ tên khách.';
const DOB_INVALID = 'Ngày sinh không hợp lệ. Nhập theo dạng ngày/tháng/năm, ví dụ 17/05/1990.';

const blankToNull = (s: string) => (s.trim() === '' ? null : s.trim());

/** One screen with the 8 fields in legal order; saves with whatever is filled in (only the name is required). */
export function GuestForm({ guest, busy, onSave, onCancel }: Props) {
  const [idType, setIdType] = useState<IdType | null>(guest?.idType ?? null);
  const [idNumber, setIdNumber] = useState(guest?.idNumber ?? '');
  const [fullName, setFullName] = useState(guest?.fullName ?? '');
  const [dob, setDob] = useState(isoToDob(guest?.dateOfBirth ?? null));
  const [placeOfBirth, setPlaceOfBirth] = useState(guest?.placeOfBirth ?? '');
  const [gender, setGender] = useState<Gender | null>(guest?.gender ?? null);
  const [nationality, setNationality] = useState(guest ? (guest.nationality ?? '') : 'Việt Nam');
  const [homeAddress, setHomeAddress] = useState(guest?.homeAddress ?? '');
  const [error, setError] = useState<string | null>(null);
  const [badField, setBadField] = useState<'name' | 'dob' | null>(null);

  const nameRef = useRef<HTMLInputElement>(null);
  const dobRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (badField === 'name') nameRef.current?.focus();
    if (badField === 'dob') dobRef.current?.focus();
  }, [badField, error]);

  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (busy) return;
    if (fullName.trim() === '') {
      setError(NAME_REQUIRED);
      setBadField('name');
      return;
    }
    const isoDob = dobToIso(dob);
    if (isoDob === null) {
      setError(DOB_INVALID);
      setBadField('dob');
      return;
    }
    setError(null);
    setBadField(null);
    onSave({
      idType,
      idNumber: blankToNull(idNumber),
      fullName: fullName.trim(),
      dateOfBirth: isoDob === '' ? null : isoDob,
      placeOfBirth: blankToNull(placeOfBirth),
      gender,
      nationality: blankToNull(nationality),
      homeAddress: blankToNull(homeAddress),
    });
  };

  return (
    <form className="guest-form" onSubmit={submit} noValidate>
      <h2 className="panel-title">{guest ? 'Sửa thông tin khách' : 'Thêm khách'}</h2>

      {error && (
        <div className="banner" role="alert">
          <span>{error}</span>
        </div>
      )}

      <fieldset className="field">
        <legend className="field-label">Loại giấy tờ</legend>
        <div className="choices">
          {ID_TYPES.map((t) => (
            <button
              key={t}
              type="button"
              className={`btn choice${idType === t ? ' choice-on' : ''}`}
              aria-pressed={idType === t}
              onClick={() => setIdType(idType === t ? null : t)}
            >
              {ID_TYPE_LABEL[t]}
            </button>
          ))}
        </div>
      </fieldset>

      <label className="field">
        <span className="field-label">Số giấy tờ</span>
        <input className="field-input" value={idNumber} onChange={(e) => setIdNumber(e.target.value)} />
      </label>

      <label className="field">
        <span className="field-label">Họ tên</span>
        <input
          ref={nameRef}
          className="field-input"
          value={fullName}
          aria-invalid={badField === 'name'}
          onChange={(e) => setFullName(e.target.value)}
        />
      </label>

      <label className="field">
        <span className="field-label">Ngày sinh (ngày/tháng/năm)</span>
        <input
          ref={dobRef}
          className="field-input"
          inputMode="numeric"
          placeholder="17/05/1990"
          value={dob}
          aria-invalid={badField === 'dob'}
          onChange={(e) => setDob(e.target.value)}
        />
      </label>

      <label className="field">
        <span className="field-label">Nơi sinh</span>
        <input className="field-input" value={placeOfBirth} onChange={(e) => setPlaceOfBirth(e.target.value)} />
      </label>

      <fieldset className="field">
        <legend className="field-label">Giới tính</legend>
        <div className="choices">
          {GENDERS.map((g) => (
            <button
              key={g}
              type="button"
              className={`btn choice${gender === g ? ' choice-on' : ''}`}
              aria-pressed={gender === g}
              onClick={() => setGender(gender === g ? null : g)}
            >
              {GENDER_LABEL[g]}
            </button>
          ))}
        </div>
      </fieldset>

      <label className="field">
        <span className="field-label">Quốc tịch</span>
        <input className="field-input" value={nationality} onChange={(e) => setNationality(e.target.value)} />
      </label>

      <label className="field">
        <span className="field-label">Địa chỉ thường trú (không bắt buộc)</span>
        <input className="field-input" value={homeAddress} onChange={(e) => setHomeAddress(e.target.value)} />
      </label>

      <div className="dialog-actions">
        <button type="button" className="btn btn-secondary" onClick={onCancel} disabled={busy}>
          Quay lại
        </button>
        <button type="submit" className="btn btn-primary" disabled={busy}>
          Lưu
        </button>
      </div>
    </form>
  );
}
