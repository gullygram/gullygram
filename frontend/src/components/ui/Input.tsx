import React, { useState } from 'react';
import { Eye, EyeOff } from 'lucide-react';
import clsx from 'clsx';

interface InputProps extends React.InputHTMLAttributes<HTMLInputElement> {
    label?: string;
    error?: string;
    icon?: React.ReactNode;
    showPasswordToggle?: boolean;
}

export const Input: React.FC<InputProps> = ({
    label,
    error,
    icon,
    type = 'text',
    showPasswordToggle = false,
    className,
    ...props
}) => {
    const [showPassword, setShowPassword] = useState(false);
    const inputType = showPasswordToggle ? (showPassword ? 'text' : 'password') : type;

    return (
        <div className="w-full">
            {label && (
                <label className="block text-sm font-medium theme-text mb-2">
                    {label}
                </label>
            )}
            <div className="relative">
                {icon && (
                    <div className="absolute left-4 top-1/2 -translate-y-1/2 theme-text-mut">
                        {icon}
                    </div>
                )}
                <input
                    type={inputType}
                    className={clsx(
                        'w-full rounded-md border theme-input px-4 py-3 text-base transition-all',
                        'focus:outline-none focus:ring-2 focus:ring-accent/40',
                        error ? 'border-red-500 border-2' : '',
                        icon && 'pl-12',
                        showPasswordToggle && 'pr-12',
                        className
                    )}
                    {...props}
                />
                {showPasswordToggle && type === 'password' && (
                    <button
                        type="button"
                        onClick={() => setShowPassword(!showPassword)}
                        className="absolute right-4 top-1/2 -translate-y-1/2 theme-text-mut hover:opacity-70 transition-opacity"
                    >
                        {showPassword ? <EyeOff size={20} /> : <Eye size={20} />}
                    </button>
                )}
            </div>
            {error && (
                <p className="mt-1 text-sm text-red-500">{error}</p>
            )}
        </div>
    );
};
